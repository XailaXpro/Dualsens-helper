#include <jni.h>
#include <android/log.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <poll.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <sys/ioctl.h>
#include <unistd.h>
#include <dirent.h>
#include <stdatomic.h>

#define TAG "DualSenseEvdev"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

static pthread_t worker;
static atomic_int active = 0;
static pthread_mutex_t state_lock = PTHREAD_MUTEX_INITIALIZER;
static int device_fd = -1;
static int connected = 0;
static int16_t axes[4] = {0,0,0,0};
static uint8_t triggers[2] = {0,0};
static uint16_t buttons = 0;
static char device_name[256] = "DualSense not found";

static int16_t normalize_axis(int value, int minimum, int maximum) {
    if (maximum <= minimum) return 0;
    double center = (minimum + maximum) / 2.0;
    double half = (maximum - minimum) / 2.0;
    double v = (value - center) / half;
    if (v > 1.0) v = 1.0;
    if (v < -1.0) v = -1.0;
    return (int16_t)(v * 32767.0);
}
static uint8_t normalize_trigger(int value, int minimum, int maximum) {
    if (maximum <= minimum) return 0;
    double v = (double)(value - minimum) / (double)(maximum - minimum);
    if (v < 0) v = 0; if (v > 1) v = 1;
    return (uint8_t)(v * 255.0);
}
static void set_button(unsigned code, int down) {
    int bit = -1;
    switch (code) {
        case BTN_SOUTH: bit=0; break; case BTN_EAST: bit=1; break;
        case BTN_WEST: bit=2; break; case BTN_NORTH: bit=3; break;
        case BTN_TL: bit=4; break; case BTN_TR: bit=5; break;
        case BTN_TL2: bit=6; break; case BTN_TR2: bit=7; break;
        case BTN_SELECT: bit=8; break; case BTN_START: bit=9; break;
        case BTN_THUMBL: bit=10; break; case BTN_THUMBR: bit=11; break;
        case BTN_DPAD_UP: bit=12; break; case BTN_DPAD_DOWN: bit=13; break;
        case BTN_DPAD_LEFT: bit=14; break; case BTN_DPAD_RIGHT: bit=15; break;
        default: break;
    }
    if (bit < 0) return;
    if (down) buttons |= (uint16_t)(1u << bit);
    else buttons &= (uint16_t)~(1u << bit);
}
#define WORD_BITS (sizeof(unsigned long) * 8)
#define BIT_WORD(n) ((n) / WORD_BITS)
#define BIT_MASK(n) (1UL << ((n) % WORD_BITS))
static int test_bit(const unsigned long *bits, unsigned int bit) {
    return (bits[BIT_WORD(bit)] & BIT_MASK(bit)) != 0;
}

/* Sony exposes several event nodes with the same device name (including
 * touchpad-only nodes). Select only the node that actually carries gamepad
 * buttons and the primary stick axes. */
static int is_dualsense(int fd, char *name, size_t cap) {
    struct input_id id;
    unsigned long ev_bits[(EV_MAX + WORD_BITS) / WORD_BITS] = {0};
    unsigned long key_bits[(KEY_MAX + WORD_BITS) / WORD_BITS] = {0};
    unsigned long abs_bits[(ABS_MAX + WORD_BITS) / WORD_BITS] = {0};
    memset(&id, 0, sizeof(id));
    if (ioctl(fd, EVIOCGID, &id) < 0) return 0;
    memset(name, 0, cap);
    if (ioctl(fd, EVIOCGNAME(cap - 1), name) < 0) return 0;

    int sony_id = id.vendor == 0x054c &&
        (id.product == 0x0ce6 || id.product == 0x0df2);
    int sony_name = strstr(name, "DualSense") != NULL ||
        strstr(name, "Wireless Controller") != NULL;
    if (!sony_id && !sony_name) return 0;

    if (ioctl(fd, EVIOCGBIT(0, sizeof(ev_bits)), ev_bits) < 0) return 0;
    if (!test_bit(ev_bits, EV_KEY) || !test_bit(ev_bits, EV_ABS)) return 0;
    if (ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(key_bits)), key_bits) < 0) return 0;
    if (ioctl(fd, EVIOCGBIT(EV_ABS, sizeof(abs_bits)), abs_bits) < 0) return 0;

    /* Require face-button events and X/Y stick axes; this rejects the
       Wireless Controller Touchpad event node seen on some Android builds. */
    return test_bit(key_bits, BTN_SOUTH) &&
        test_bit(key_bits, BTN_EAST) &&
        test_bit(abs_bits, ABS_X) &&
        test_bit(abs_bits, ABS_Y);
}
static int find_device(void) {
    DIR *dir = opendir("/dev/input");
    if (!dir) return -1;
    struct dirent *entry;
    int found = -1;
    while ((entry = readdir(dir)) != NULL) {
        if (strncmp(entry->d_name, "event", 5) != 0) continue;
        char path[256];
        snprintf(path, sizeof(path), "/dev/input/%s", entry->d_name);
        int fd = open(path, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
        if (fd < 0) continue;
        char name[256];
        if (is_dualsense(fd, name, sizeof(name))) {
            if (ioctl(fd, EVIOCGRAB, 1) == 0) {
                pthread_mutex_lock(&state_lock);
                device_fd = fd; connected = 1;
                snprintf(device_name, sizeof(device_name), "%s (%s)", name, path);
                memset(axes, 0, sizeof(axes)); memset(triggers, 0, sizeof(triggers)); buttons = 0;
                pthread_mutex_unlock(&state_lock);
                LOGI("grabbed %s", device_name);
                found = fd;
                break;
            }
            LOGE("EVIOCGRAB failed for %s: %s", path, strerror(errno));
        }
        close(fd);
    }
    closedir(dir);
    return found;
}
static void process_event(int fd, const struct input_event *ev) {
    if (ev->type == EV_KEY) {
        pthread_mutex_lock(&state_lock); set_button(ev->code, ev->value != 0); pthread_mutex_unlock(&state_lock);
    } else if (ev->type == EV_ABS) {
        struct input_absinfo info;
        if (ioctl(fd, EVIOCGABS(ev->code), &info) < 0) return;
        pthread_mutex_lock(&state_lock);
        switch (ev->code) {
            case ABS_X: axes[0] = normalize_axis(ev->value, info.minimum, info.maximum); break;
            case ABS_Y: axes[1] = normalize_axis(ev->value, info.minimum, info.maximum); break;
            case ABS_RX: axes[2] = normalize_axis(ev->value, info.minimum, info.maximum); break;
            case ABS_RY: axes[3] = normalize_axis(ev->value, info.minimum, info.maximum); break;
            case ABS_Z: triggers[0] = normalize_trigger(ev->value, info.minimum, info.maximum); break;
            case ABS_RZ: triggers[1] = normalize_trigger(ev->value, info.minimum, info.maximum); break;
            case ABS_HAT0X:
                set_button(BTN_DPAD_LEFT, ev->value < 0); set_button(BTN_DPAD_RIGHT, ev->value > 0); break;
            case ABS_HAT0Y:
                set_button(BTN_DPAD_UP, ev->value < 0); set_button(BTN_DPAD_DOWN, ev->value > 0); break;
            default: break;
        }
        pthread_mutex_unlock(&state_lock);
    }
}
static void release_device(void) {
    pthread_mutex_lock(&state_lock);
    int fd = device_fd; device_fd = -1; connected = 0;
    memset(axes, 0, sizeof(axes)); memset(triggers, 0, sizeof(triggers)); buttons = 0;
    snprintf(device_name, sizeof(device_name), "DualSense disconnected");
    pthread_mutex_unlock(&state_lock);
    if (fd >= 0) { ioctl(fd, EVIOCGRAB, 0); close(fd); }
}
static void *reader_thread(void *unused) {
    (void)unused;
    while (atomic_load(&active)) {
        int fd = find_device();
        if (fd < 0) { usleep(500000); continue; }
        while (atomic_load(&active)) {
            struct pollfd pfd = {.fd=fd,.events=POLLIN};
            int result = poll(&pfd, 1, 500);
            if (result < 0 && errno == EINTR) continue;
            if (result < 0 || (pfd.revents & (POLLHUP|POLLERR|POLLNVAL))) break;
            if (result == 0) continue;
            struct input_event events[32];
            ssize_t n = read(fd, events, sizeof(events));
            if (n <= 0) { if (errno == EAGAIN || errno == EINTR) continue; break; }
            size_t count = (size_t)n / sizeof(struct input_event);
            for (size_t i=0; i<count; i++) process_event(fd, &events[i]);
        }
        release_device();
    }
    release_device();
    return NULL;
}

JNIEXPORT jboolean JNICALL Java_com_xailaxpro_dualsensebridge_hid_NativeDualSenseInput_nativeStart(JNIEnv *env, jobject thiz) {
    (void)env; (void)thiz;
    if (atomic_exchange(&active, 1)) return JNI_TRUE;
    if (pthread_create(&worker, NULL, reader_thread, NULL) != 0) { atomic_store(&active,0); return JNI_FALSE; }
    return JNI_TRUE;
}
JNIEXPORT void JNICALL Java_com_xailaxpro_dualsensebridge_hid_NativeDualSenseInput_nativeStop(JNIEnv *env, jobject thiz) {
    (void)env; (void)thiz;
    if (!atomic_exchange(&active, 0)) return;
    pthread_join(worker, NULL);
    release_device();
}
JNIEXPORT jbyteArray JNICALL Java_com_xailaxpro_dualsensebridge_hid_NativeDualSenseInput_nativeReport(JNIEnv *env, jobject thiz) {
    (void)thiz;
    int16_t a[4]; uint8_t t[2]; uint16_t b;
    pthread_mutex_lock(&state_lock);
    memcpy(a, axes, sizeof(a)); memcpy(t, triggers, sizeof(t)); b=buttons;
    pthread_mutex_unlock(&state_lock);
    uint8_t report[12];
    for (int i=0;i<4;i++) { report[i*2]=(uint8_t)(a[i]&0xff); report[i*2+1]=(uint8_t)((a[i]>>8)&0xff); }
    report[8]=t[0]; report[9]=t[1]; report[10]=(uint8_t)(b&0xff); report[11]=(uint8_t)(b>>8);
    jbyteArray out=(*env)->NewByteArray(env,12);
    if (out) (*env)->SetByteArrayRegion(env,out,0,12,(jbyte*)report);
    return out;
}
JNIEXPORT jstring JNICALL Java_com_xailaxpro_dualsensebridge_hid_NativeDualSenseInput_nativeStatus(JNIEnv *env, jobject thiz) {
    (void)thiz; char copy[256];
    pthread_mutex_lock(&state_lock); snprintf(copy,sizeof(copy),"%s",device_name); pthread_mutex_unlock(&state_lock);
    return (*env)->NewStringUTF(env,copy);
}
