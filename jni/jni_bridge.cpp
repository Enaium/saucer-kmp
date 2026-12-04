#include <jni.h>

#include <cstdint>
#include <cstdio>
#include <string>
#include <vector>

#include <saucer/app.h>
#include <saucer/desktop.h>
#include <saucer/icon.h>
#include <saucer/loop.h>
#include <saucer/navigation.h>
#include <saucer/pdf.h>
#include <saucer/permission.h>
#include <saucer/scheme.h>
#include <saucer/stash.h>
#include <saucer/url.h>
#include <saucer/webview.h>
#include <saucer/window.h>

#ifdef __APPLE__
#import <Cocoa/Cocoa.h>

@interface SaucerMenuTarget : NSObject
{
  @public
    saucer_webview *webview;
}
- (void)reloadPage:(id)sender;
- (void)toggleDevTools:(id)sender;
@end

@implementation SaucerMenuTarget
- (void)reloadPage:(id)sender
{
    if (webview != nullptr)
    {
        saucer_webview_reload(webview);
    }
}

- (void)toggleDevTools:(id)sender
{
    if (webview != nullptr)
    {
        saucer_webview_set_dev_tools(webview, !saucer_webview_dev_tools(webview));
    }
}
@end

static SaucerMenuTarget *g_menu_target = nil;

static NSMenuItem *menu_item(NSString *title, SEL action, NSString *key)
{
    return [[[NSMenuItem alloc] initWithTitle:title action:action keyEquivalent:key] autorelease];
}

static NSMenuItem *target_menu_item(NSString *title, SEL action, NSString *key, id target)
{
    NSMenuItem *item = menu_item(title, action, key);
    [item setTarget:target];
    return item;
}
#endif

// ===========================================================================
// JVM / callback plumbing
// ===========================================================================

static JavaVM *g_vm = nullptr;
static jclass g_callbacks = nullptr;

static jmethodID m_applicationRun;
static jmethodID m_applicationPost;
static jmethodID m_applicationQuit;
static jmethodID m_windowDecorated;
static jmethodID m_windowMaximize;
static jmethodID m_windowMinimize;
static jmethodID m_windowClosed;
static jmethodID m_windowResize;
static jmethodID m_windowFocus;
static jmethodID m_windowClose;
static jmethodID m_webviewPermission;
static jmethodID m_webviewFullscreen;
static jmethodID m_webviewDomReady;
static jmethodID m_webviewNavigated;
static jmethodID m_webviewNavigate;
static jmethodID m_webviewMessage;
static jmethodID m_webviewRequest;
static jmethodID m_webviewFavicon;
static jmethodID m_webviewTitle;
static jmethodID m_webviewLoad;
static jmethodID m_schemeHandler;

static JNIEnv *callback_env()
{
    if (g_vm == nullptr)
    {
        return nullptr;
    }

    JNIEnv *env = nullptr;
    if (g_vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_8) == JNI_EDETACHED)
    {
        g_vm->AttachCurrentThread(reinterpret_cast<void **>(&env), nullptr);
    }

    return env;
}

static bool callbacks_ready()
{
    return g_callbacks != nullptr;
}

template <typename T>
static T *from_handle(jlong handle)
{
    return reinterpret_cast<T *>(static_cast<intptr_t>(handle));
}

static jlong to_handle(const void *pointer)
{
    return static_cast<jlong>(reinterpret_cast<intptr_t>(pointer));
}

// ===========================================================================
// C -> JVM callback trampolines
// ===========================================================================

static saucer_policy on_application_quit(saucer_application *, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return SAUCER_POLICY_BLOCK;
    }
    return static_cast<saucer_policy>(env->CallStaticIntMethod(g_callbacks, m_applicationQuit, to_handle(userdata)));
}

static void on_application_run(saucer_application *app, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return;
    }
    env->CallStaticVoidMethod(g_callbacks, m_applicationRun, to_handle(userdata), to_handle(app));
}

static void on_application_finish(saucer_application *, void *) {}

static void on_application_post(void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return;
    }
    env->CallStaticVoidMethod(g_callbacks, m_applicationPost, to_handle(userdata));
}

static void on_window_decorated(saucer_window *, saucer_window_decoration decoration, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_windowDecorated, to_handle(userdata), static_cast<jint>(decoration));
}

static void on_window_maximize(saucer_window *, bool value, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_windowMaximize, to_handle(userdata), static_cast<jboolean>(value));
}

static void on_window_minimize(saucer_window *, bool value, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_windowMinimize, to_handle(userdata), static_cast<jboolean>(value));
}

static void on_window_closed(saucer_window *, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_windowClosed, to_handle(userdata));
}

static void on_window_resize(saucer_window *, int width, int height, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_windowResize, to_handle(userdata), width, height);
}

static void on_window_focus(saucer_window *, bool value, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_windowFocus, to_handle(userdata), static_cast<jboolean>(value));
}

static saucer_policy on_window_close(saucer_window *, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return SAUCER_POLICY_ALLOW;
    }
    return static_cast<saucer_policy>(env->CallStaticIntMethod(g_callbacks, m_windowClose, to_handle(userdata)));
}

static saucer_status on_webview_permission(saucer_webview *, saucer_permission_request *request, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return SAUCER_STATE_UNHANDLED;
    }

    auto *copy = saucer_permission_request_copy(request);
    auto result = env->CallStaticIntMethod(g_callbacks, m_webviewPermission, to_handle(userdata), to_handle(copy));
    saucer_permission_request_free(copy);
    return static_cast<saucer_status>(result);
}

static saucer_policy on_webview_fullscreen(saucer_webview *, bool value, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return SAUCER_POLICY_BLOCK;
    }
    return static_cast<saucer_policy>(
        env->CallStaticIntMethod(g_callbacks, m_webviewFullscreen, to_handle(userdata), static_cast<jboolean>(value)));
}

static void on_webview_dom_ready(saucer_webview *, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_webviewDomReady, to_handle(userdata));
}

static void on_webview_navigated(saucer_webview *, saucer_url *url, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;

    // The C wrapper's URL is only valid during the callback. The copy is
    // owned by the Kotlin Url wrapper and closed by the user.
    env->CallStaticVoidMethod(g_callbacks, m_webviewNavigated, to_handle(userdata), to_handle(saucer_url_copy(url)));
}

static saucer_policy on_webview_navigate(saucer_webview *, saucer_navigation *navigation, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return SAUCER_POLICY_ALLOW;
    }

    auto *url = saucer_url_copy(saucer_navigation_url(navigation));
    auto result = env->CallStaticIntMethod(
        g_callbacks,
        m_webviewNavigate,
        to_handle(userdata),
        to_handle(url),
        static_cast<jboolean>(saucer_navigation_new_window(navigation)),
        static_cast<jboolean>(saucer_navigation_redirection(navigation)),
        static_cast<jboolean>(saucer_navigation_user_initiated(navigation)));

    return static_cast<saucer_policy>(result);
}

static saucer_status on_webview_message(saucer_webview *, const char *message, size_t size, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready())
    {
        return SAUCER_STATE_UNHANDLED;
    }

    jstring value = env->NewStringUTF(std::string(message, size).c_str());
    auto result = env->CallStaticIntMethod(g_callbacks, m_webviewMessage, to_handle(userdata), value);
    env->DeleteLocalRef(value);
    return static_cast<saucer_status>(result);
}

static void on_webview_request(saucer_webview *, saucer_url *url, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_webviewRequest, to_handle(userdata), to_handle(saucer_url_copy(url)));
}

static void on_webview_favicon(saucer_webview *, saucer_icon *icon, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_webviewFavicon, to_handle(userdata), to_handle(saucer_icon_copy(icon)));
}

static void on_webview_title(saucer_webview *, const char *title, size_t size, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;

    jstring value = env->NewStringUTF(std::string(title, size).c_str());
    env->CallStaticVoidMethod(g_callbacks, m_webviewTitle, to_handle(userdata), value);
    env->DeleteLocalRef(value);
}

static void on_webview_load(saucer_webview *, saucer_state state, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;
    env->CallStaticVoidMethod(g_callbacks, m_webviewLoad, to_handle(userdata), static_cast<jint>(state));
}

static void on_scheme(saucer_scheme_request *request, saucer_scheme_executor *executor, void *userdata)
{
    auto *env = callback_env();
    if (env == nullptr || !callbacks_ready()) return;

    // Scheme requests/executors are callback-scoped. Kotlin gets copies and
    // can copy() them to extend their lifetime.
    auto *request_copy = saucer_scheme_request_copy(request);
    auto *executor_copy = saucer_scheme_executor_copy(executor);
    env->CallStaticVoidMethod(
        g_callbacks, m_schemeHandler, to_handle(userdata), to_handle(request_copy), to_handle(executor_copy));
    saucer_scheme_request_free(request_copy);
    saucer_scheme_executor_free(executor_copy);
}

// ===========================================================================
// JNI helpers
// ===========================================================================

static std::string to_std(JNIEnv *env, jstring value)
{
    if (value == nullptr)
    {
        return {};
    }
    const char *chars = env->GetStringUTFChars(value, nullptr);
    std::string result = chars ? chars : "";
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

static jstring to_java(JNIEnv *env, const std::string &value)
{
    return env->NewStringUTF(value.c_str());
}

static jlongArray result_pair(JNIEnv *env, jlong handle, jint error)
{
    jlong values[2] = {handle, error};
    auto *array = env->NewLongArray(2);
    env->SetLongArrayRegion(array, 0, 2, values);
    return array;
}

static jintArray int_array(JNIEnv *env, std::initializer_list<jint> values)
{
    auto *array = env->NewIntArray(static_cast<jsize>(values.size()));
    env->SetIntArrayRegion(array, 0, static_cast<jsize>(values.size()), values.begin());
    return array;
}

static jbyteArray bytes(JNIEnv *env, const void *data, size_t size)
{
    auto *array = env->NewByteArray(static_cast<jsize>(size));
    if (size > 0)
    {
        env->SetByteArrayRegion(array, 0, static_cast<jsize>(size), static_cast<const jbyte *>(data));
    }
    return array;
}

template <typename T>
static std::string read_string(void (*function)(T *, char *, size_t *), T *object)
{
    size_t size = 0;
    function(object, nullptr, &size);

    std::string result(size, '\0');
    if (size > 0)
    {
        function(object, result.data(), &size);
    }
    return result;
}

static std::string stash_string(saucer_stash *stash)
{
    auto *data = reinterpret_cast<const char *>(saucer_stash_data(stash));
    return std::string(data, saucer_stash_size(stash));
}

static jstring window_screen_string(JNIEnv *env, saucer_screen *screen)
{
    int x = 0, y = 0, w = 0, h = 0;
    saucer_screen_position(screen, &x, &y);
    saucer_screen_size(screen, &w, &h);

    std::string value = std::string(saucer_screen_name(screen)) + "\x01" + std::to_string(x) + "\x01" +
                        std::to_string(y) + "\x01" + std::to_string(w) + "\x01" + std::to_string(h);
    return to_java(env, value);
}

static std::string filter_data(JNIEnv *env, jobjectArray filters)
{
    std::string result;
    if (filters == nullptr)
    {
        return result;
    }

    jsize count = env->GetArrayLength(filters);
    for (jsize index = 0; index < count; ++index)
    {
        auto *element = static_cast<jstring>(env->GetObjectArrayElement(filters, index));
        result += to_std(env, element);
        result.push_back('\0');
        env->DeleteLocalRef(element);
    }
    return result;
}

static saucer_picker_options *picker_options(JNIEnv *env, jstring initial, jobjectArray filters, std::string &filter_storage)
{
    auto *options = saucer_picker_options_new();
    if (initial != nullptr)
    {
        auto value = to_std(env, initial);
        saucer_picker_options_set_initial(options, value.c_str());
    }

    filter_storage = filter_data(env, filters);
    if (!filter_storage.empty())
    {
        saucer_picker_options_set_filters(options, filter_storage.data(), filter_storage.size());
    }
    return options;
}

static jstring pick_path(
    JNIEnv *env,
    saucer_desktop *desktop,
    saucer_picker_options *options,
    void (*function)(saucer_desktop *, saucer_picker_options *, char *, size_t *, int *))
{
    size_t size = 0;
    int error = 0;
    function(desktop, options, nullptr, &size, &error);
    if (error != 0 || size == 0)
    {
        return nullptr;
    }

    std::string result(size, '\0');
    function(desktop, options, result.data(), &size, &error);
    if (error != 0)
    {
        return nullptr;
    }
    return to_java(env, result);
}

static jbyteArray pick_paths(
    JNIEnv *env,
    saucer_desktop *desktop,
    saucer_picker_options *options,
    void (*function)(saucer_desktop *, saucer_picker_options *, char *, size_t *, int *))
{
    size_t size = 0;
    int error = 0;
    function(desktop, options, nullptr, &size, &error);
    if (error != 0 || size == 0)
    {
        return nullptr;
    }

    std::string result(size, '\0');
    function(desktop, options, result.data(), &size, &error);
    if (error != 0)
    {
        return nullptr;
    }
    return bytes(env, result.data(), result.size());
}

// ===========================================================================
// Library initialization
// ===========================================================================

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *)
{
    g_vm = vm;

    JNIEnv *env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_8) != JNI_OK)
    {
        return JNI_VERSION_1_8;
    }

    auto local = env->FindClass("cn/enaium/saucer/internal/JvmCallbacks");
    if (local == nullptr)
    {
        env->ExceptionClear();
        return JNI_VERSION_1_8;
    }

    g_callbacks = static_cast<jclass>(env->NewGlobalRef(local));
    env->DeleteLocalRef(local);

#define CACHE(NAME, SIGNATURE) m_##NAME = env->GetStaticMethodID(g_callbacks, #NAME, SIGNATURE)
    CACHE(applicationRun, "(JJ)V");
    CACHE(applicationPost, "(J)V");
    CACHE(applicationQuit, "(J)I");
    CACHE(windowDecorated, "(JI)V");
    CACHE(windowMaximize, "(JZ)V");
    CACHE(windowMinimize, "(JZ)V");
    CACHE(windowClosed, "(J)V");
    CACHE(windowResize, "(JII)V");
    CACHE(windowFocus, "(JZ)V");
    CACHE(windowClose, "(J)I");
    CACHE(webviewPermission, "(JJ)I");
    CACHE(webviewFullscreen, "(JZ)I");
    CACHE(webviewDomReady, "(J)V");
    CACHE(webviewNavigated, "(JJ)V");
    CACHE(webviewNavigate, "(JJZZZ)I");
    CACHE(webviewMessage, "(JLjava/lang/String;)I");
    CACHE(webviewRequest, "(JJ)V");
    CACHE(webviewFavicon, "(JJ)V");
    CACHE(webviewTitle, "(JLjava/lang/String;)V");
    CACHE(webviewLoad, "(JI)V");
    CACHE(schemeHandler, "(JJJ)V");
#undef CACHE

    return JNI_VERSION_1_8;
}

// ===========================================================================
// Application
// ===========================================================================

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nVersion(JNIEnv *env, jobject)
{
    return to_java(env, saucer_version());
}

extern "C" JNIEXPORT jlongArray JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationNew(
    JNIEnv *env, jobject, jstring id, jboolean quit_on_last_window_closed)
{
    auto value = to_std(env, id);
    auto *options = saucer_application_options_new(value.c_str());
    saucer_application_options_set_quit_on_last_window_closed(options, quit_on_last_window_closed);

    int error = 0;
    auto *app = saucer_application_new(options, &error);
    saucer_application_options_free(options);
    return result_pair(env, to_handle(app), error);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationFree(JNIEnv *, jobject, jlong app)
{
    saucer_application_free(from_handle<saucer_application>(app));
}

extern "C" JNIEXPORT jboolean JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationThreadSafe(
    JNIEnv *, jobject, jlong app)
{
    return saucer_application_thread_safe(from_handle<saucer_application>(app));
}

extern "C" JNIEXPORT jobjectArray JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationScreens(
    JNIEnv *env, jobject, jlong app)
{
    size_t size = 0;
    saucer_application_screens(from_handle<saucer_application>(app), nullptr, &size);

    std::vector<saucer_screen *> screens(size);
    if (size > 0)
    {
        saucer_application_screens(from_handle<saucer_application>(app), screens.data(), &size);
    }

    jclass string_class = env->FindClass("java/lang/String");
    auto *result = env->NewObjectArray(static_cast<jsize>(size), string_class, nullptr);
    for (size_t index = 0; index < size; ++index)
    {
        auto *screen = screens[index];
        jstring value = window_screen_string(env, screen);
        env->SetObjectArrayElement(result, static_cast<jsize>(index), value);
        env->DeleteLocalRef(value);
        saucer_screen_free(screen);
    }
    env->DeleteLocalRef(string_class);
    return result;
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationPost(
    JNIEnv *, jobject, jlong app, jlong callback)
{
    saucer_application_post(from_handle<saucer_application>(app), on_application_post,
                            reinterpret_cast<void *>(static_cast<intptr_t>(callback)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationQuit(JNIEnv *, jobject, jlong app)
{
    saucer_application_quit(from_handle<saucer_application>(app));
}

extern "C" JNIEXPORT jint JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationRun(
    JNIEnv *, jobject, jlong app, jlong callback)
{
    return saucer_application_run(from_handle<saucer_application>(app), on_application_run, on_application_finish,
                                   reinterpret_cast<void *>(static_cast<intptr_t>(callback)));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationOnQuit(
    JNIEnv *, jobject, jlong app, jlong callback)
{
    return static_cast<jlong>(saucer_application_on(
        from_handle<saucer_application>(app), SAUCER_APPLICATION_EVENT_QUIT, reinterpret_cast<void *>(on_application_quit),
        false, reinterpret_cast<void *>(static_cast<intptr_t>(callback))));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationOff(
    JNIEnv *, jobject, jlong app, jint event, jlong listener)
{
    saucer_application_off(from_handle<saucer_application>(app), static_cast<saucer_application_event>(event),
                           static_cast<size_t>(listener));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nApplicationOffAll(
    JNIEnv *, jobject, jlong app, jint event)
{
    saucer_application_off_all(from_handle<saucer_application>(app), static_cast<saucer_application_event>(event));
}

// ===========================================================================
// Window
// ===========================================================================

extern "C" JNIEXPORT jlongArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowNew(
    JNIEnv *env, jobject, jlong application)
{
    int error = 0;
    auto *window = saucer_window_new(from_handle<saucer_application>(application), &error);
    return result_pair(env, to_handle(window), error);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowFree(JNIEnv *, jobject, jlong window)
{
    saucer_window_free(from_handle<saucer_window>(window));
}

#define WINDOW_BOOL(NAME, FUNCTION)                                                                                    \
    extern "C" JNIEXPORT jboolean JNICALL Java_cn_enaium_saucer_internal_Jni_##NAME(JNIEnv *, jobject, jlong window)    \
    {                                                                                                                  \
        return FUNCTION(from_handle<saucer_window>(window));                                                           \
    }

WINDOW_BOOL(nWindowVisible, saucer_window_visible)
WINDOW_BOOL(nWindowFocused, saucer_window_focused)
WINDOW_BOOL(nWindowMinimized, saucer_window_minimized)
WINDOW_BOOL(nWindowMaximized, saucer_window_maximized)
WINDOW_BOOL(nWindowResizable, saucer_window_resizable)
WINDOW_BOOL(nWindowFullscreen, saucer_window_fullscreen)
WINDOW_BOOL(nWindowAlwaysOnTop, saucer_window_always_on_top)
WINDOW_BOOL(nWindowClickThrough, saucer_window_click_through)

#undef WINDOW_BOOL

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowTitle(
    JNIEnv *env, jobject, jlong window)
{
    auto *value = from_handle<saucer_window>(window);
    return to_java(env, read_string(saucer_window_title, value));
}

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowBackground(
    JNIEnv *env, jobject, jlong window)
{
    uint8_t r = 0, g = 0, b = 0, a = 0;
    saucer_window_background(from_handle<saucer_window>(window), &r, &g, &b, &a);
    return int_array(env, {r, g, b, a});
}

extern "C" JNIEXPORT jint JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowDecorations(
    JNIEnv *, jobject, jlong window)
{
    return saucer_window_decorations(from_handle<saucer_window>(window));
}

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSize(
    JNIEnv *env, jobject, jlong window)
{
    int w = 0, h = 0;
    saucer_window_size(from_handle<saucer_window>(window), &w, &h);
    return int_array(env, {w, h});
}

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowMaxSize(
    JNIEnv *env, jobject, jlong window)
{
    int w = 0, h = 0;
    saucer_window_max_size(from_handle<saucer_window>(window), &w, &h);
    return int_array(env, {w, h});
}

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowMinSize(
    JNIEnv *env, jobject, jlong window)
{
    int w = 0, h = 0;
    saucer_window_min_size(from_handle<saucer_window>(window), &w, &h);
    return int_array(env, {w, h});
}

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowPosition(
    JNIEnv *env, jobject, jlong window)
{
    int x = 0, y = 0;
    saucer_window_position(from_handle<saucer_window>(window), &x, &y);
    return int_array(env, {x, y});
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowScreen(
    JNIEnv *env, jobject, jlong window)
{
    auto *screen = saucer_window_screen(from_handle<saucer_window>(window));
    if (screen == nullptr)
    {
        return nullptr;
    }
    auto *result = window_screen_string(env, screen);
    saucer_screen_free(screen);
    return result;
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowHide(JNIEnv *, jobject, jlong window)
{
    saucer_window_hide(from_handle<saucer_window>(window));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowShow(JNIEnv *, jobject, jlong window)
{
    saucer_window_show(from_handle<saucer_window>(window));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowClose(JNIEnv *, jobject, jlong window)
{
    saucer_window_close(from_handle<saucer_window>(window));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowFocus(JNIEnv *, jobject, jlong window)
{
    saucer_window_focus(from_handle<saucer_window>(window));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowStartDrag(
    JNIEnv *, jobject, jlong window)
{
    saucer_window_start_drag(from_handle<saucer_window>(window));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowStartResize(
    JNIEnv *, jobject, jlong window, jint edge)
{
    saucer_window_start_resize(from_handle<saucer_window>(window), static_cast<saucer_window_edge>(edge));
}

#define WINDOW_SET_BOOL(NAME, FUNCTION)                                                                                \
    extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_##NAME(                                       \
        JNIEnv *, jobject, jlong window, jboolean value)                                                               \
    {                                                                                                                  \
        FUNCTION(from_handle<saucer_window>(window), value);                                                           \
    }

WINDOW_SET_BOOL(nWindowSetMinimized, saucer_window_set_minimized)
WINDOW_SET_BOOL(nWindowSetMaximized, saucer_window_set_maximized)
WINDOW_SET_BOOL(nWindowSetResizable, saucer_window_set_resizable)
WINDOW_SET_BOOL(nWindowSetFullscreen, saucer_window_set_fullscreen)
WINDOW_SET_BOOL(nWindowSetAlwaysOnTop, saucer_window_set_always_on_top)
WINDOW_SET_BOOL(nWindowSetClickThrough, saucer_window_set_click_through)

#undef WINDOW_SET_BOOL

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetIcon(
    JNIEnv *, jobject, jlong window, jlong icon)
{
    saucer_window_set_icon(from_handle<saucer_window>(window), from_handle<saucer_icon>(icon));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetTitle(
    JNIEnv *env, jobject, jlong window, jstring title)
{
    auto value = to_std(env, title);
    saucer_window_set_title(from_handle<saucer_window>(window), value.c_str());
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetBackground(
    JNIEnv *, jobject, jlong window, jint r, jint g, jint b, jint a)
{
    saucer_window_set_background(from_handle<saucer_window>(window), r, g, b, a);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetDecorations(
    JNIEnv *, jobject, jlong window, jint decoration)
{
    saucer_window_set_decorations(from_handle<saucer_window>(window), static_cast<saucer_window_decoration>(decoration));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetSize(
    JNIEnv *, jobject, jlong window, jint w, jint h)
{
    saucer_window_set_size(from_handle<saucer_window>(window), w, h);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetMaxSize(
    JNIEnv *, jobject, jlong window, jint w, jint h)
{
    saucer_window_set_max_size(from_handle<saucer_window>(window), w, h);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetMinSize(
    JNIEnv *, jobject, jlong window, jint w, jint h)
{
    saucer_window_set_min_size(from_handle<saucer_window>(window), w, h);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowSetPosition(
    JNIEnv *, jobject, jlong window, jint x, jint y)
{
    saucer_window_set_position(from_handle<saucer_window>(window), x, y);
}

#define WINDOW_EVENT(NAME, EVENT, CALLBACK)                                                                            \
    extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_##NAME(                                      \
        JNIEnv *, jobject, jlong window, jlong callback)                                                               \
    {                                                                                                                  \
        return static_cast<jlong>(saucer_window_on(from_handle<saucer_window>(window), EVENT,                          \
                                                   reinterpret_cast<void *>(CALLBACK), false,                           \
                                                   reinterpret_cast<void *>(static_cast<intptr_t>(callback))));        \
    }

WINDOW_EVENT(nWindowOnDecorated, SAUCER_WINDOW_EVENT_DECORATED, on_window_decorated)
WINDOW_EVENT(nWindowOnMaximize, SAUCER_WINDOW_EVENT_MAXIMIZE, on_window_maximize)
WINDOW_EVENT(nWindowOnMinimize, SAUCER_WINDOW_EVENT_MINIMIZE, on_window_minimize)
WINDOW_EVENT(nWindowOnClosed, SAUCER_WINDOW_EVENT_CLOSED, on_window_closed)
WINDOW_EVENT(nWindowOnResize, SAUCER_WINDOW_EVENT_RESIZE, on_window_resize)
WINDOW_EVENT(nWindowOnFocus, SAUCER_WINDOW_EVENT_FOCUS, on_window_focus)
WINDOW_EVENT(nWindowOnClose, SAUCER_WINDOW_EVENT_CLOSE, on_window_close)

#undef WINDOW_EVENT

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowOff(
    JNIEnv *, jobject, jlong window, jint event, jlong listener)
{
    saucer_window_off(from_handle<saucer_window>(window), static_cast<saucer_window_event>(event),
                      static_cast<size_t>(listener));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWindowOffAll(
    JNIEnv *, jobject, jlong window, jint event)
{
    saucer_window_off_all(from_handle<saucer_window>(window), static_cast<saucer_window_event>(event));
}

// ===========================================================================
// Webview
// ===========================================================================

extern "C" JNIEXPORT jlongArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewNew(
    JNIEnv *env,
    jobject,
    jlong window,
    jboolean attributes,
    jboolean persistent_cookies,
    jboolean hardware_acceleration,
    jstring storage_path,
    jstring user_agent,
    jobjectArray browser_flags)
{
    auto *options = saucer_webview_options_new(from_handle<saucer_window>(window));
    saucer_webview_options_set_attributes(options, attributes);
    saucer_webview_options_set_persistent_cookies(options, persistent_cookies);
    saucer_webview_options_set_hardware_acceleration(options, hardware_acceleration);

    if (storage_path != nullptr)
    {
        auto value = to_std(env, storage_path);
        saucer_webview_options_set_storage_path(options, value.c_str());
    }

    if (user_agent != nullptr)
    {
        auto value = to_std(env, user_agent);
        saucer_webview_options_set_user_agent(options, value.c_str());
    }

    if (browser_flags != nullptr)
    {
        jsize count = env->GetArrayLength(browser_flags);
        for (jsize index = 0; index < count; ++index)
        {
            auto *element = static_cast<jstring>(env->GetObjectArrayElement(browser_flags, index));
            auto value = to_std(env, element);
            saucer_webview_options_append_browser_flag(options, value.c_str());
            env->DeleteLocalRef(element);
        }
    }

    int error = 0;
    auto *webview = saucer_webview_new(options, &error);
    saucer_webview_options_free(options);
    return result_pair(env, to_handle(webview), error);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewFree(JNIEnv *, jobject, jlong webview)
{
    saucer_webview_free(from_handle<saucer_webview>(webview));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewUrl(JNIEnv *, jobject, jlong webview)
{
    return to_handle(saucer_webview_url(from_handle<saucer_webview>(webview)));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewFavicon(
    JNIEnv *, jobject, jlong webview)
{
    return to_handle(saucer_webview_favicon(from_handle<saucer_webview>(webview)));
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewPageTitle(
    JNIEnv *env, jobject, jlong webview)
{
    auto *value = from_handle<saucer_webview>(webview);
    return to_java(env, read_string(saucer_webview_page_title, value));
}

#define WEBVIEW_BOOL(NAME, FUNCTION)                                                                                   \
    extern "C" JNIEXPORT jboolean JNICALL Java_cn_enaium_saucer_internal_Jni_##NAME(JNIEnv *, jobject, jlong webview)   \
    {                                                                                                                  \
        return FUNCTION(from_handle<saucer_webview>(webview));                                                         \
    }

WEBVIEW_BOOL(nWebviewDevTools, saucer_webview_dev_tools)
WEBVIEW_BOOL(nWebviewContextMenu, saucer_webview_context_menu)
WEBVIEW_BOOL(nWebviewForceDark, saucer_webview_force_dark)

#undef WEBVIEW_BOOL

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewBackground(
    JNIEnv *env, jobject, jlong webview)
{
    uint8_t r = 0, g = 0, b = 0, a = 0;
    saucer_webview_background(from_handle<saucer_webview>(webview), &r, &g, &b, &a);
    return int_array(env, {r, g, b, a});
}

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewBounds(
    JNIEnv *env, jobject, jlong webview)
{
    int x = 0, y = 0, w = 0, h = 0;
    saucer_webview_bounds(from_handle<saucer_webview>(webview), &x, &y, &w, &h);
    return int_array(env, {x, y, w, h});
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewSetUrl(
    JNIEnv *, jobject, jlong webview, jlong url)
{
    saucer_webview_set_url(from_handle<saucer_webview>(webview), from_handle<saucer_url>(url));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewSetUrlString(
    JNIEnv *env, jobject, jlong webview, jstring url)
{
    auto value = to_std(env, url);
    saucer_webview_set_url_str(from_handle<saucer_webview>(webview), value.c_str());
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewSetHtml(
    JNIEnv *env, jobject, jlong webview, jstring html)
{
    auto value = to_std(env, html);
    saucer_webview_set_html(from_handle<saucer_webview>(webview), value.c_str());
}

#define WEBVIEW_SET_BOOL(NAME, FUNCTION)                                                                               \
    extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_##NAME(                                       \
        JNIEnv *, jobject, jlong webview, jboolean value)                                                              \
    {                                                                                                                  \
        FUNCTION(from_handle<saucer_webview>(webview), value);                                                         \
    }

WEBVIEW_SET_BOOL(nWebviewSetDevTools, saucer_webview_set_dev_tools)
WEBVIEW_SET_BOOL(nWebviewSetContextMenu, saucer_webview_set_context_menu)
WEBVIEW_SET_BOOL(nWebviewSetForceDark, saucer_webview_set_force_dark)

#undef WEBVIEW_SET_BOOL

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewSetBackground(
    JNIEnv *, jobject, jlong webview, jint r, jint g, jint b, jint a)
{
    saucer_webview_set_background(from_handle<saucer_webview>(webview), r, g, b, a);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewResetBounds(
    JNIEnv *, jobject, jlong webview)
{
    saucer_webview_reset_bounds(from_handle<saucer_webview>(webview));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewSetBounds(
    JNIEnv *, jobject, jlong webview, jint x, jint y, jint w, jint h)
{
    saucer_webview_set_bounds(from_handle<saucer_webview>(webview), x, y, w, h);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewBack(JNIEnv *, jobject, jlong webview)
{
    saucer_webview_back(from_handle<saucer_webview>(webview));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewForward(JNIEnv *, jobject, jlong webview)
{
    saucer_webview_forward(from_handle<saucer_webview>(webview));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewReload(JNIEnv *, jobject, jlong webview)
{
    saucer_webview_reload(from_handle<saucer_webview>(webview));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewServe(
    JNIEnv *env, jobject, jlong webview, jstring path)
{
    auto value = to_std(env, path);
    saucer_webview_serve(from_handle<saucer_webview>(webview), value.c_str());
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewEmbed(
    JNIEnv *env, jobject, jlong webview, jstring path, jbyteArray content, jstring mime)
{
    auto path_value = to_std(env, path);
    auto mime_value = to_std(env, mime);

    jsize size = env->GetArrayLength(content);
    std::vector<uint8_t> buffer(size);
    env->GetByteArrayRegion(content, 0, size, reinterpret_cast<jbyte *>(buffer.data()));

    auto *stash = saucer_stash_new_from(buffer.data(), buffer.size());
    saucer_webview_embed(from_handle<saucer_webview>(webview), path_value.c_str(), stash, mime_value.c_str());
    saucer_stash_free(stash);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewUnembedAll(
    JNIEnv *, jobject, jlong webview)
{
    saucer_webview_unembed_all(from_handle<saucer_webview>(webview));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewUnembed(
    JNIEnv *env, jobject, jlong webview, jstring path)
{
    auto value = to_std(env, path);
    saucer_webview_unembed(from_handle<saucer_webview>(webview), value.c_str());
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewExecute(
    JNIEnv *env, jobject, jlong webview, jstring code)
{
    auto value = to_std(env, code);
    saucer_webview_execute(from_handle<saucer_webview>(webview), value.c_str());
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewInject(
    JNIEnv *env, jobject, jlong webview, jstring code, jint time, jboolean no_frames, jboolean clearable)
{
    auto value = to_std(env, code);
    return static_cast<jlong>(saucer_webview_inject(from_handle<saucer_webview>(webview), value.c_str(),
                                                    static_cast<saucer_script_time>(time), no_frames, clearable));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewUninjectAll(
    JNIEnv *, jobject, jlong webview)
{
    saucer_webview_uninject_all(from_handle<saucer_webview>(webview));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewUninject(
    JNIEnv *, jobject, jlong webview, jlong id)
{
    saucer_webview_uninject(from_handle<saucer_webview>(webview), static_cast<size_t>(id));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewHandleScheme(
    JNIEnv *env, jobject, jlong webview, jstring name, jlong callback)
{
    auto value = to_std(env, name);
    saucer_webview_handle_scheme(from_handle<saucer_webview>(webview), value.c_str(), on_scheme,
                                 reinterpret_cast<void *>(static_cast<intptr_t>(callback)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewRemoveScheme(
    JNIEnv *env, jobject, jlong webview, jstring name)
{
    auto value = to_std(env, name);
    saucer_webview_remove_scheme(from_handle<saucer_webview>(webview), value.c_str());
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewRegisterScheme(
    JNIEnv *env, jobject, jstring name)
{
    auto value = to_std(env, name);
    saucer_webview_register_scheme(value.c_str());
}

#define WEBVIEW_EVENT(NAME, EVENT, CALLBACK)                                                                           \
    extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_##NAME(                                      \
        JNIEnv *, jobject, jlong webview, jlong callback)                                                              \
    {                                                                                                                  \
        return static_cast<jlong>(saucer_webview_on(from_handle<saucer_webview>(webview), EVENT,                       \
                                                    reinterpret_cast<void *>(CALLBACK), false,                          \
                                                    reinterpret_cast<void *>(static_cast<intptr_t>(callback))));       \
    }

WEBVIEW_EVENT(nWebviewOnPermission, SAUCER_WEBVIEW_EVENT_PERMISSION, on_webview_permission)
WEBVIEW_EVENT(nWebviewOnFullscreen, SAUCER_WEBVIEW_EVENT_FULLSCREEN, on_webview_fullscreen)
WEBVIEW_EVENT(nWebviewOnDomReady, SAUCER_WEBVIEW_EVENT_DOM_READY, on_webview_dom_ready)
WEBVIEW_EVENT(nWebviewOnNavigated, SAUCER_WEBVIEW_EVENT_NAVIGATED, on_webview_navigated)
WEBVIEW_EVENT(nWebviewOnNavigate, SAUCER_WEBVIEW_EVENT_NAVIGATE, on_webview_navigate)
WEBVIEW_EVENT(nWebviewOnMessage, SAUCER_WEBVIEW_EVENT_MESSAGE, on_webview_message)
WEBVIEW_EVENT(nWebviewOnRequest, SAUCER_WEBVIEW_EVENT_REQUEST, on_webview_request)
WEBVIEW_EVENT(nWebviewOnFavicon, SAUCER_WEBVIEW_EVENT_FAVICON, on_webview_favicon)
WEBVIEW_EVENT(nWebviewOnTitle, SAUCER_WEBVIEW_EVENT_TITLE, on_webview_title)
WEBVIEW_EVENT(nWebviewOnLoad, SAUCER_WEBVIEW_EVENT_LOAD, on_webview_load)

#undef WEBVIEW_EVENT

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewOff(
    JNIEnv *, jobject, jlong webview, jint event, jlong listener)
{
    saucer_webview_off(from_handle<saucer_webview>(webview), static_cast<saucer_webview_event>(event),
                       static_cast<size_t>(listener));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nWebviewOffAll(
    JNIEnv *, jobject, jlong webview, jint event)
{
    saucer_webview_off_all(from_handle<saucer_webview>(webview), static_cast<saucer_webview_event>(event));
}

// ===========================================================================
// Url
// ===========================================================================

extern "C" JNIEXPORT jlongArray JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlParse(
    JNIEnv *env, jobject, jstring value)
{
    auto text = to_std(env, value);
    int error = 0;
    auto *url = saucer_url_new_parse(text.c_str(), &error);
    return result_pair(env, to_handle(url), error);
}

extern "C" JNIEXPORT jlongArray JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlFrom(
    JNIEnv *env, jobject, jstring value)
{
    auto text = to_std(env, value);
    int error = 0;
    auto *url = saucer_url_new_from(text.c_str(), &error);
    return result_pair(env, to_handle(url), error);
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlNew(
    JNIEnv *env, jobject, jstring scheme, jstring host, jint port, jstring path)
{
    auto scheme_value = to_std(env, scheme);
    auto host_value = host == nullptr ? std::string{} : to_std(env, host);
    auto path_value = to_std(env, path);

    size_t port_value = port >= 0 ? static_cast<size_t>(port) : 0;
    auto *url = saucer_url_new_opts(scheme_value.c_str(), host == nullptr ? nullptr : host_value.c_str(),
                                    port >= 0 ? &port_value : nullptr, path_value.c_str());
    return to_handle(url);
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlString(
    JNIEnv *env, jobject, jlong url)
{
    return to_java(env, read_string(saucer_url_string, from_handle<saucer_url>(url)));
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlPath(
    JNIEnv *env, jobject, jlong url)
{
    return to_java(env, read_string(saucer_url_path, from_handle<saucer_url>(url)));
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlScheme(
    JNIEnv *env, jobject, jlong url)
{
    return to_java(env, read_string(saucer_url_scheme, from_handle<saucer_url>(url)));
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlHost(
    JNIEnv *env, jobject, jlong url)
{
    return to_java(env, read_string(saucer_url_host, from_handle<saucer_url>(url)));
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlUser(
    JNIEnv *env, jobject, jlong url)
{
    return to_java(env, read_string(saucer_url_user, from_handle<saucer_url>(url)));
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlPassword(
    JNIEnv *env, jobject, jlong url)
{
    return to_java(env, read_string(saucer_url_password, from_handle<saucer_url>(url)));
}

extern "C" JNIEXPORT jint JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlPort(JNIEnv *, jobject, jlong url)
{
    size_t port = 0;
    if (!saucer_url_port(from_handle<saucer_url>(url), &port))
    {
        return -1;
    }
    return static_cast<jint>(port);
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlCopy(JNIEnv *, jobject, jlong url)
{
    return to_handle(saucer_url_copy(from_handle<saucer_url>(url)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nUrlFree(JNIEnv *, jobject, jlong url)
{
    saucer_url_free(from_handle<saucer_url>(url));
}

// ===========================================================================
// Stash
// ===========================================================================

static std::vector<uint8_t> byte_vector(JNIEnv *env, jbyteArray array)
{
    jsize size = array == nullptr ? 0 : env->GetArrayLength(array);
    std::vector<uint8_t> buffer(size);
    if (size > 0)
    {
        env->GetByteArrayRegion(array, 0, size, reinterpret_cast<jbyte *>(buffer.data()));
    }
    return buffer;
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nStashNew(
    JNIEnv *env, jobject, jbyteArray content)
{
    auto buffer = byte_vector(env, content);
    return to_handle(saucer_stash_new_from(buffer.data(), buffer.size()));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nStashNewFromString(
    JNIEnv *env, jobject, jstring value)
{
    auto text = to_std(env, value);
    return to_handle(saucer_stash_new_from_str(text.c_str()));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nStashNewEmpty(JNIEnv *, jobject)
{
    return to_handle(saucer_stash_new_empty());
}

extern "C" JNIEXPORT jbyteArray JNICALL Java_cn_enaium_saucer_internal_Jni_nStashData(
    JNIEnv *env, jobject, jlong stash)
{
    auto *value = from_handle<saucer_stash>(stash);
    return bytes(env, saucer_stash_data(value), saucer_stash_size(value));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nStashSize(
    JNIEnv *, jobject, jlong stash)
{
    return static_cast<jlong>(saucer_stash_size(from_handle<saucer_stash>(stash)));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nStashCopy(JNIEnv *, jobject, jlong stash)
{
    return to_handle(saucer_stash_copy(from_handle<saucer_stash>(stash)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nStashFree(JNIEnv *, jobject, jlong stash)
{
    saucer_stash_free(from_handle<saucer_stash>(stash));
}

// ===========================================================================
// Icon
// ===========================================================================

extern "C" JNIEXPORT jboolean JNICALL Java_cn_enaium_saucer_internal_Jni_nIconEmpty(
    JNIEnv *, jobject, jlong icon)
{
    return saucer_icon_empty(from_handle<saucer_icon>(icon));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nIconData(
    JNIEnv *, jobject, jlong icon)
{
    return to_handle(saucer_icon_data(from_handle<saucer_icon>(icon)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nIconSave(
    JNIEnv *env, jobject, jlong icon, jstring path)
{
    auto value = to_std(env, path);
    saucer_icon_save(from_handle<saucer_icon>(icon), value.c_str());
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nIconCopy(
    JNIEnv *, jobject, jlong icon)
{
    return to_handle(saucer_icon_copy(from_handle<saucer_icon>(icon)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nIconFree(
    JNIEnv *, jobject, jlong icon)
{
    saucer_icon_free(from_handle<saucer_icon>(icon));
}

extern "C" JNIEXPORT jlongArray JNICALL Java_cn_enaium_saucer_internal_Jni_nIconNewFromFile(
    JNIEnv *env, jobject, jstring path)
{
    auto value = to_std(env, path);
    int error = 0;
    auto *icon = saucer_icon_new_from_file(value.c_str(), &error);
    return result_pair(env, to_handle(icon), error);
}

extern "C" JNIEXPORT jlongArray JNICALL Java_cn_enaium_saucer_internal_Jni_nIconNewFromStash(
    JNIEnv *env, jobject, jlong stash)
{
    int error = 0;
    auto *icon = saucer_icon_new_from_stash(from_handle<saucer_stash>(stash), &error);
    return result_pair(env, to_handle(icon), error);
}

// ===========================================================================
// Scheme
// ===========================================================================

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeResponseNew(
    JNIEnv *env, jobject, jbyteArray content, jstring mime)
{
    auto buffer = byte_vector(env, content);
    auto mime_value = to_std(env, mime);

    auto *stash = saucer_stash_new_from(buffer.data(), buffer.size());
    auto *response = saucer_scheme_response_new(stash, mime_value.c_str());
    saucer_stash_free(stash);
    return to_handle(response);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeResponseAppendHeader(
    JNIEnv *env, jobject, jlong response, jstring name, jstring value)
{
    auto name_value = to_std(env, name);
    auto header_value = to_std(env, value);
    saucer_scheme_response_append_header(from_handle<saucer_scheme_response>(response), name_value.c_str(),
                                         header_value.c_str());
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeResponseSetStatus(
    JNIEnv *, jobject, jlong response, jint status)
{
    saucer_scheme_response_set_status(from_handle<saucer_scheme_response>(response), status);
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeResponseFree(
    JNIEnv *, jobject, jlong response)
{
    saucer_scheme_response_free(from_handle<saucer_scheme_response>(response));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeRequestUrl(
    JNIEnv *, jobject, jlong request)
{
    return to_handle(saucer_scheme_request_url(from_handle<saucer_scheme_request>(request)));
}

extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeRequestMethod(
    JNIEnv *env, jobject, jlong request)
{
    return to_java(env, read_string(saucer_scheme_request_method, from_handle<saucer_scheme_request>(request)));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeRequestContent(
    JNIEnv *, jobject, jlong request)
{
    return to_handle(saucer_scheme_request_content(from_handle<saucer_scheme_request>(request)));
}

extern "C" JNIEXPORT jbyteArray JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeRequestHeaders(
    JNIEnv *env, jobject, jlong request)
{
    auto *value = from_handle<saucer_scheme_request>(request);
    size_t size = 0;
    saucer_scheme_request_headers(value, nullptr, &size);
    if (size == 0)
    {
        return bytes(env, nullptr, 0);
    }

    std::string headers(size, '\0');
    saucer_scheme_request_headers(value, headers.data(), &size);
    return bytes(env, headers.data(), size);
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeRequestCopy(
    JNIEnv *, jobject, jlong request)
{
    return to_handle(saucer_scheme_request_copy(from_handle<saucer_scheme_request>(request)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeRequestFree(
    JNIEnv *, jobject, jlong request)
{
    saucer_scheme_request_free(from_handle<saucer_scheme_request>(request));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeExecutorReject(
    JNIEnv *, jobject, jlong executor, jint error)
{
    saucer_scheme_executor_reject(from_handle<saucer_scheme_executor>(executor), static_cast<saucer_scheme_error>(error));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeExecutorAccept(
    JNIEnv *, jobject, jlong executor, jlong response)
{
    saucer_scheme_executor_accept(from_handle<saucer_scheme_executor>(executor),
                                  from_handle<saucer_scheme_response>(response));
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeExecutorCopy(
    JNIEnv *, jobject, jlong executor)
{
    return to_handle(saucer_scheme_executor_copy(from_handle<saucer_scheme_executor>(executor)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nSchemeExecutorFree(
    JNIEnv *, jobject, jlong executor)
{
    saucer_scheme_executor_free(from_handle<saucer_scheme_executor>(executor));
}

// ===========================================================================
// Permission
// ===========================================================================

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nPermissionRequestUrl(
    JNIEnv *, jobject, jlong request)
{
    return to_handle(saucer_permission_request_url(from_handle<saucer_permission_request>(request)));
}

extern "C" JNIEXPORT jint JNICALL Java_cn_enaium_saucer_internal_Jni_nPermissionRequestType(
    JNIEnv *, jobject, jlong request)
{
    return saucer_permission_request_type(from_handle<saucer_permission_request>(request));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nPermissionRequestAccept(
    JNIEnv *, jobject, jlong request, jboolean value)
{
    saucer_permission_request_accept(from_handle<saucer_permission_request>(request), value);
}

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nPermissionRequestCopy(
    JNIEnv *, jobject, jlong request)
{
    return to_handle(saucer_permission_request_copy(from_handle<saucer_permission_request>(request)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nPermissionRequestFree(
    JNIEnv *, jobject, jlong request)
{
    saucer_permission_request_free(from_handle<saucer_permission_request>(request));
}

// ===========================================================================
// Desktop module
// ===========================================================================

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nDesktopNew(
    JNIEnv *, jobject, jlong application)
{
    return to_handle(saucer_desktop_new(from_handle<saucer_application>(application)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nDesktopFree(
    JNIEnv *, jobject, jlong desktop)
{
    saucer_desktop_free(from_handle<saucer_desktop>(desktop));
}

extern "C" JNIEXPORT jintArray JNICALL Java_cn_enaium_saucer_internal_Jni_nDesktopMousePosition(
    JNIEnv *env, jobject, jlong desktop)
{
    int x = 0, y = 0;
    saucer_desktop_mouse_position(from_handle<saucer_desktop>(desktop), &x, &y);
    return int_array(env, {x, y});
}

#define DESKTOP_PICK(NAME, FUNCTION)                                                                                   \
    extern "C" JNIEXPORT jstring JNICALL Java_cn_enaium_saucer_internal_Jni_##NAME(                                    \
        JNIEnv *env, jobject, jlong desktop, jstring initial, jobjectArray filters)                                    \
    {                                                                                                                  \
        std::string filter_storage;                                                                                    \
        auto *options = picker_options(env, initial, filters, filter_storage);                                          \
        auto *result = pick_path(env, from_handle<saucer_desktop>(desktop), options, FUNCTION);                         \
        saucer_picker_options_free(options);                                                                           \
        return result;                                                                                                 \
    }

DESKTOP_PICK(nDesktopPickFile, saucer_picker_pick_file)
DESKTOP_PICK(nDesktopPickFolder, saucer_picker_pick_folder)
DESKTOP_PICK(nDesktopSave, saucer_picker_save)

#undef DESKTOP_PICK

extern "C" JNIEXPORT jbyteArray JNICALL Java_cn_enaium_saucer_internal_Jni_nDesktopPickFiles(
    JNIEnv *env, jobject, jlong desktop, jstring initial, jobjectArray filters)
{
    std::string filter_storage;
    auto *options = picker_options(env, initial, filters, filter_storage);
    auto *result = pick_paths(env, from_handle<saucer_desktop>(desktop), options, saucer_picker_pick_files);
    saucer_picker_options_free(options);
    return result;
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nDesktopOpen(
    JNIEnv *env, jobject, jlong desktop, jstring target)
{
    auto value = to_std(env, target);
    saucer_desktop_open(from_handle<saucer_desktop>(desktop), value.c_str());
}

// ===========================================================================
// Pdf module
// ===========================================================================

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nPdfNew(
    JNIEnv *, jobject, jlong webview)
{
    return to_handle(saucer_pdf_new(from_handle<saucer_webview>(webview)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nPdfFree(JNIEnv *, jobject, jlong pdf)
{
    saucer_pdf_free(from_handle<saucer_pdf>(pdf));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nPdfSave(
    JNIEnv *env, jobject, jlong pdf, jstring file, jdouble width, jdouble height, jboolean landscape)
{
    auto value = to_std(env, file);
    auto *settings = saucer_pdf_settings_new(value.c_str());
    saucer_pdf_settings_set_size(settings, width, height);
    saucer_pdf_settings_set_orientation(settings,
                                        landscape ? SAUCER_PDF_LAYOUT_LANDSCAPE : SAUCER_PDF_LAYOUT_PORTRAIT);
    saucer_pdf_save(from_handle<saucer_pdf>(pdf), settings);
    saucer_pdf_settings_free(settings);
}

// ===========================================================================
// Loop module
// ===========================================================================

extern "C" JNIEXPORT jlong JNICALL Java_cn_enaium_saucer_internal_Jni_nLoopNew(
    JNIEnv *, jobject, jlong application)
{
    return to_handle(saucer_loop_new(from_handle<saucer_application>(application)));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nLoopFree(JNIEnv *, jobject, jlong loop)
{
    saucer_loop_free(from_handle<saucer_loop>(loop));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nLoopRun(JNIEnv *, jobject, jlong loop)
{
    saucer_loop_run(from_handle<saucer_loop>(loop));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nLoopIteration(JNIEnv *, jobject, jlong loop)
{
    saucer_loop_iteration(from_handle<saucer_loop>(loop));
}

extern "C" JNIEXPORT void JNICALL Java_cn_enaium_saucer_internal_Jni_nLoopQuit(JNIEnv *, jobject, jlong loop)
{
    saucer_loop_quit(from_handle<saucer_loop>(loop));
}

// ===========================================================================
// macOS global menu
// ===========================================================================

extern "C" JNIEXPORT jboolean JNICALL
Java_cn_enaium_saucer_internal_Jni_nInstallMacosMenu(JNIEnv *, jobject, jlong webview)
{
#ifdef __APPLE__
    @autoreleasepool
    {
        auto *target = [[SaucerMenuTarget alloc] init];
        target->webview = from_handle<saucer_webview>(webview);

        [g_menu_target release];
        g_menu_target = target;

        NSString *app_name = [[NSProcessInfo processInfo] processName];
        NSMenu *main_menu = [[[NSMenu alloc] initWithTitle:@"Main"] autorelease];

        // Application
        NSMenuItem *app_item = menu_item(app_name, nil, @"");
        [main_menu addItem:app_item];
        NSMenu *app_menu = [[[NSMenu alloc] initWithTitle:app_name] autorelease];
        [app_item setSubmenu:app_menu];
        [app_menu addItem:menu_item([@"About " stringByAppendingString:app_name],
                                    @selector(orderFrontStandardAboutPanel:), @"")];
        [app_menu addItem:[NSMenuItem separatorItem]];
        [app_menu addItem:menu_item([@"Hide " stringByAppendingString:app_name], @selector(hide:), @"h")];
        NSMenuItem *hide_others = menu_item(@"Hide Others", @selector(hideOtherApplications:), @"h");
        [hide_others setKeyEquivalentModifierMask:NSEventModifierFlagOption | NSEventModifierFlagCommand];
        [app_menu addItem:hide_others];
        [app_menu addItem:menu_item(@"Show All", @selector(unhideAllApplications:), @"")];
        [app_menu addItem:[NSMenuItem separatorItem]];
        [app_menu addItem:menu_item([@"Quit " stringByAppendingString:app_name], @selector(terminate:), @"q")];

        // File
        NSMenuItem *file_item = menu_item(@"File", nil, @"");
        [main_menu addItem:file_item];
        NSMenu *file_menu = [[[NSMenu alloc] initWithTitle:@"File"] autorelease];
        [file_item setSubmenu:file_menu];
        [file_menu addItem:target_menu_item(@"Reload", @selector(reloadPage:), @"r", target)];
        [file_menu addItem:menu_item(@"Close Window", @selector(performClose:), @"w")];

        // Edit
        NSMenuItem *edit_item = menu_item(@"Edit", nil, @"");
        [main_menu addItem:edit_item];
        NSMenu *edit_menu = [[[NSMenu alloc] initWithTitle:@"Edit"] autorelease];
        [edit_item setSubmenu:edit_menu];
        [edit_menu addItem:menu_item(@"Undo", @selector(undo:), @"z")];
        [edit_menu addItem:menu_item(@"Redo", @selector(redo:), @"Z")];
        [edit_menu addItem:[NSMenuItem separatorItem]];
        [edit_menu addItem:menu_item(@"Cut", @selector(cut:), @"x")];
        [edit_menu addItem:menu_item(@"Copy", @selector(copy:), @"c")];
        [edit_menu addItem:menu_item(@"Paste", @selector(paste:), @"v")];
        [edit_menu addItem:[NSMenuItem separatorItem]];
        [edit_menu addItem:menu_item(@"Select All", @selector(selectAll:), @"a")];

        // View
        NSMenuItem *view_item = menu_item(@"View", nil, @"");
        [main_menu addItem:view_item];
        NSMenu *view_menu = [[[NSMenu alloc] initWithTitle:@"View"] autorelease];
        [view_item setSubmenu:view_menu];
        NSMenuItem *dev_tools = target_menu_item(@"Toggle Developer Tools", @selector(toggleDevTools:), @"i", target);
        [dev_tools setKeyEquivalentModifierMask:NSEventModifierFlagOption | NSEventModifierFlagCommand];
        [view_menu addItem:dev_tools];

        // Window
        NSMenuItem *window_item = menu_item(@"Window", nil, @"");
        [main_menu addItem:window_item];
        NSMenu *window_menu = [[[NSMenu alloc] initWithTitle:@"Window"] autorelease];
        [window_item setSubmenu:window_menu];
        [window_menu addItem:menu_item(@"Minimize", @selector(performMiniaturize:), @"m")];
        [window_menu addItem:menu_item(@"Zoom", @selector(performZoom:), @"")];
        [window_menu addItem:menu_item(@"Close", @selector(performClose:), @"")];

        [NSApplication.sharedApplication setMainMenu:main_menu];
        [NSApplication.sharedApplication setWindowsMenu:window_menu];
        return JNI_TRUE;
    }
#else
    (void) webview;
    return JNI_FALSE;
#endif
}
