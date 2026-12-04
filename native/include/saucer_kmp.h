/*
 * C-compatible declaration of the saucer C bindings used by the
 * Kotlin/Native cinterop tool.
 *
 * The upstream headers are C++-only (they use `enum name : underlying` and
 * omit the `enum` tag in parameter types), so cinterop cannot parse them as C.
 * This header mirrors the ABI with plain C typedefs. It must be kept in sync
 * with native/patches and the upstream bindings' headers.
 */
#pragma once

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C"
{
#endif

    // -----------------------------------------------------------------------
    // Opaque handles
    // -----------------------------------------------------------------------

    typedef struct saucer_screen saucer_screen;
    typedef struct saucer_application saucer_application;
    typedef struct saucer_application_options saucer_application_options;
    typedef struct saucer_window saucer_window;
    typedef struct saucer_webview saucer_webview;
    typedef struct saucer_webview_options saucer_webview_options;
    typedef struct saucer_url saucer_url;
    typedef struct saucer_icon saucer_icon;
    typedef struct saucer_stash saucer_stash;
    typedef struct saucer_navigation saucer_navigation;
    typedef struct saucer_permission_request saucer_permission_request;
    typedef struct saucer_scheme_request saucer_scheme_request;
    typedef struct saucer_scheme_response saucer_scheme_response;
    typedef struct saucer_scheme_executor saucer_scheme_executor;
    typedef struct saucer_desktop saucer_desktop;
    typedef struct saucer_picker_options saucer_picker_options;
    typedef struct saucer_pdf saucer_pdf;
    typedef struct saucer_pdf_settings saucer_pdf_settings;
    typedef struct saucer_loop saucer_loop;

    // -----------------------------------------------------------------------
    // Scalar enums (fixed underlying types upstream)
    // -----------------------------------------------------------------------

    typedef uint8_t saucer_policy;
    typedef uint8_t saucer_status;
    typedef uint8_t saucer_state;
    typedef uint8_t saucer_script_time;
    typedef uint8_t saucer_window_edge;
    typedef uint8_t saucer_window_decoration;
    typedef uint8_t saucer_window_event;
    typedef uint8_t saucer_webview_event;
    typedef uint8_t saucer_application_event;
    typedef uint8_t saucer_permission_type;
    typedef int16_t saucer_scheme_error;
    typedef uint8_t saucer_pdf_layout;

#define SAUCER_POLICY_ALLOW 0
#define SAUCER_POLICY_BLOCK 1

#define SAUCER_STATE_HANDLED 0
#define SAUCER_STATE_UNHANDLED 1

#define SAUCER_STATE_STARTED 0
#define SAUCER_STATE_FINISHED 1

#define SAUCER_SCRIPT_TIME_CREATION 0
#define SAUCER_SCRIPT_TIME_READY 1

#define SAUCER_WINDOW_DECORATION_NONE 0
#define SAUCER_WINDOW_DECORATION_PARTIAL 1
#define SAUCER_WINDOW_DECORATION_FULL 2

#define SAUCER_WINDOW_EDGE_TOP 1
#define SAUCER_WINDOW_EDGE_BOTTOM 2
#define SAUCER_WINDOW_EDGE_LEFT 4
#define SAUCER_WINDOW_EDGE_RIGHT 8

#define SAUCER_WINDOW_EVENT_DECORATED 0
#define SAUCER_WINDOW_EVENT_MAXIMIZE 1
#define SAUCER_WINDOW_EVENT_MINIMIZE 2
#define SAUCER_WINDOW_EVENT_CLOSED 3
#define SAUCER_WINDOW_EVENT_RESIZE 4
#define SAUCER_WINDOW_EVENT_FOCUS 5
#define SAUCER_WINDOW_EVENT_CLOSE 6

#define SAUCER_WEBVIEW_EVENT_PERMISSION 0
#define SAUCER_WEBVIEW_EVENT_FULLSCREEN 1
#define SAUCER_WEBVIEW_EVENT_DOM_READY 2
#define SAUCER_WEBVIEW_EVENT_NAVIGATED 3
#define SAUCER_WEBVIEW_EVENT_NAVIGATE 4
#define SAUCER_WEBVIEW_EVENT_MESSAGE 5
#define SAUCER_WEBVIEW_EVENT_REQUEST 6
#define SAUCER_WEBVIEW_EVENT_FAVICON 7
#define SAUCER_WEBVIEW_EVENT_TITLE 8
#define SAUCER_WEBVIEW_EVENT_LOAD 9

#define SAUCER_APPLICATION_EVENT_QUIT 0

#define SAUCER_SCHEME_ERROR_NOT_FOUND 404
#define SAUCER_SCHEME_ERROR_INVALID 400
#define SAUCER_SCHEME_ERROR_DENIED 401
#define SAUCER_SCHEME_ERROR_FAILED -1

#define SAUCER_PDF_LAYOUT_PORTRAIT 0
#define SAUCER_PDF_LAYOUT_LANDSCAPE 1

    // -----------------------------------------------------------------------
    // Callbacks
    // -----------------------------------------------------------------------

    typedef saucer_policy (*saucer_application_event_quit)(saucer_application *, void *);
    typedef void (*saucer_post_callback)(void *);
    typedef void (*saucer_run_callback)(saucer_application *, void *);
    typedef void (*saucer_finish_callback)(saucer_application *, void *);

    typedef void (*saucer_window_event_decorated)(saucer_window *, saucer_window_decoration, void *);
    typedef void (*saucer_window_event_maximize)(saucer_window *, bool, void *);
    typedef void (*saucer_window_event_minimize)(saucer_window *, bool, void *);
    typedef void (*saucer_window_event_closed)(saucer_window *, void *);
    typedef void (*saucer_window_event_resize)(saucer_window *, int, int, void *);
    typedef void (*saucer_window_event_focus)(saucer_window *, bool, void *);
    typedef saucer_policy (*saucer_window_event_close)(saucer_window *, void *);

    typedef saucer_status (*saucer_webview_event_permission)(saucer_webview *, saucer_permission_request *, void *);
    typedef saucer_policy (*saucer_webview_event_fullscreen)(saucer_webview *, bool, void *);
    typedef void (*saucer_webview_event_dom_ready)(saucer_webview *, void *);
    typedef void (*saucer_webview_event_navigated)(saucer_webview *, saucer_url *, void *);
    typedef saucer_policy (*saucer_webview_event_navigate)(saucer_webview *, saucer_navigation *, void *);
    typedef saucer_status (*saucer_webview_event_message)(saucer_webview *, const char *, size_t, void *);
    typedef void (*saucer_webview_event_request)(saucer_webview *, saucer_url *, void *);
    typedef void (*saucer_webview_event_favicon)(saucer_webview *, saucer_icon *, void *);
    typedef void (*saucer_webview_event_title)(saucer_webview *, const char *, size_t, void *);
    typedef void (*saucer_webview_event_load)(saucer_webview *, saucer_state, void *);

    typedef void (*saucer_scheme_handler)(saucer_scheme_request *, saucer_scheme_executor *, void *);

    // -----------------------------------------------------------------------
    // Application
    // -----------------------------------------------------------------------

    const char *saucer_version(void);

    void saucer_screen_free(saucer_screen *);
    const char *saucer_screen_name(saucer_screen *);
    void saucer_screen_size(saucer_screen *, int *w, int *h);
    void saucer_screen_position(saucer_screen *, int *x, int *y);

    void saucer_application_options_free(saucer_application_options *);
    saucer_application_options *saucer_application_options_new(const char *id);
    void saucer_application_options_set_argc(saucer_application_options *, int);
    void saucer_application_options_set_argv(saucer_application_options *, char **);
    void saucer_application_options_set_quit_on_last_window_closed(saucer_application_options *, bool);

    void saucer_application_free(saucer_application *);
    saucer_application *saucer_application_new(saucer_application_options *, int *error);

    bool saucer_application_thread_safe(saucer_application *);
    void saucer_application_screens(saucer_application *, saucer_screen **, size_t *size);
    void saucer_application_post(saucer_application *, saucer_post_callback, void *userdata);
    void saucer_application_quit(saucer_application *);
    int saucer_application_run(saucer_application *, saucer_run_callback, saucer_finish_callback, void *userdata);
    size_t saucer_application_on(saucer_application *, saucer_application_event, void *callback, bool clearable,
                                 void *userdata);
    void saucer_application_once(saucer_application *, saucer_application_event, void *callback, void *userdata);
    void saucer_application_off(saucer_application *, saucer_application_event, size_t);
    void saucer_application_off_all(saucer_application *, saucer_application_event);
    void saucer_application_native(saucer_application *, size_t idx, void *result, size_t *size);

    // -----------------------------------------------------------------------
    // Window
    // -----------------------------------------------------------------------

    void saucer_window_free(saucer_window *);
    saucer_window *saucer_window_new(saucer_application *, int *error);

    bool saucer_window_visible(saucer_window *);
    bool saucer_window_focused(saucer_window *);
    bool saucer_window_minimized(saucer_window *);
    bool saucer_window_maximized(saucer_window *);
    bool saucer_window_resizable(saucer_window *);
    bool saucer_window_fullscreen(saucer_window *);
    bool saucer_window_always_on_top(saucer_window *);
    bool saucer_window_click_through(saucer_window *);

    void saucer_window_title(saucer_window *, char *, size_t *);
    void saucer_window_background(saucer_window *, uint8_t *r, uint8_t *g, uint8_t *b, uint8_t *a);
    int saucer_window_decorations(saucer_window *);
    void saucer_window_size(saucer_window *, int *w, int *h);
    void saucer_window_max_size(saucer_window *, int *w, int *h);
    void saucer_window_min_size(saucer_window *, int *w, int *h);
    void saucer_window_position(saucer_window *, int *x, int *y);
    saucer_screen *saucer_window_screen(saucer_window *);

    void saucer_window_hide(saucer_window *);
    void saucer_window_show(saucer_window *);
    void saucer_window_close(saucer_window *);
    void saucer_window_focus(saucer_window *);
    void saucer_window_start_drag(saucer_window *);
    void saucer_window_start_resize(saucer_window *, saucer_window_edge);

    void saucer_window_set_minimized(saucer_window *, bool);
    void saucer_window_set_maximized(saucer_window *, bool);
    void saucer_window_set_resizable(saucer_window *, bool);
    void saucer_window_set_fullscreen(saucer_window *, bool);
    void saucer_window_set_always_on_top(saucer_window *, bool);
    void saucer_window_set_click_through(saucer_window *, bool);
    void saucer_window_set_icon(saucer_window *, saucer_icon *);
    void saucer_window_set_title(saucer_window *, const char *);
    void saucer_window_set_background(saucer_window *, uint8_t r, uint8_t g, uint8_t b, uint8_t a);
    void saucer_window_set_decorations(saucer_window *, saucer_window_decoration);
    void saucer_window_set_size(saucer_window *, int w, int h);
    void saucer_window_set_max_size(saucer_window *, int w, int h);
    void saucer_window_set_min_size(saucer_window *, int w, int h);
    void saucer_window_set_position(saucer_window *, int x, int y);

    size_t saucer_window_on(saucer_window *, saucer_window_event, void *callback, bool clearable, void *userdata);
    void saucer_window_once(saucer_window *, saucer_window_event, void *callback, void *userdata);
    void saucer_window_off(saucer_window *, saucer_window_event, size_t);
    void saucer_window_off_all(saucer_window *, saucer_window_event);

    // -----------------------------------------------------------------------
    // Webview
    // -----------------------------------------------------------------------

    void saucer_webview_options_free(saucer_webview_options *);
    saucer_webview_options *saucer_webview_options_new(saucer_window *);
    void saucer_webview_options_set_attributes(saucer_webview_options *, bool);
    void saucer_webview_options_set_persistent_cookies(saucer_webview_options *, bool);
    void saucer_webview_options_set_hardware_acceleration(saucer_webview_options *, bool);
    void saucer_webview_options_set_storage_path(saucer_webview_options *, const char *);
    void saucer_webview_options_set_user_agent(saucer_webview_options *, const char *);
    void saucer_webview_options_append_browser_flag(saucer_webview_options *, const char *);

    void saucer_webview_free(saucer_webview *);
    saucer_webview *saucer_webview_new(saucer_webview_options *, int *error);

    saucer_url *saucer_webview_url(saucer_webview *);
    saucer_icon *saucer_webview_favicon(saucer_webview *);
    void saucer_webview_page_title(saucer_webview *, char *, size_t *);

    bool saucer_webview_dev_tools(saucer_webview *);
    bool saucer_webview_context_menu(saucer_webview *);
    bool saucer_webview_force_dark(saucer_webview *);
    void saucer_webview_background(saucer_webview *, uint8_t *r, uint8_t *g, uint8_t *b, uint8_t *a);
    void saucer_webview_bounds(saucer_webview *, int *x, int *y, int *w, int *h);

    void saucer_webview_set_url(saucer_webview *, saucer_url *);
    void saucer_webview_set_url_str(saucer_webview *, const char *);
    void saucer_webview_set_html(saucer_webview *, const char *);
    void saucer_webview_set_dev_tools(saucer_webview *, bool);
    void saucer_webview_set_context_menu(saucer_webview *, bool);
    void saucer_webview_set_force_dark(saucer_webview *, bool);
    void saucer_webview_set_background(saucer_webview *, uint8_t r, uint8_t g, uint8_t b, uint8_t a);
    void saucer_webview_reset_bounds(saucer_webview *);
    void saucer_webview_set_bounds(saucer_webview *, int x, int y, int w, int h);

    void saucer_webview_back(saucer_webview *);
    void saucer_webview_forward(saucer_webview *);
    void saucer_webview_reload(saucer_webview *);

    void saucer_webview_serve(saucer_webview *, const char *);
    void saucer_webview_embed(saucer_webview *, const char *path, saucer_stash *content, const char *mime);
    void saucer_webview_unembed_all(saucer_webview *);
    void saucer_webview_unembed(saucer_webview *, const char *);

    void saucer_webview_execute(saucer_webview *, const char *);
    size_t saucer_webview_inject(saucer_webview *, const char *code, saucer_script_time run_at, bool no_frames,
                                 bool clearable);
    void saucer_webview_uninject_all(saucer_webview *);
    void saucer_webview_uninject(saucer_webview *, size_t);

    void saucer_webview_handle_scheme(saucer_webview *, const char *, saucer_scheme_handler, void *userdata);
    void saucer_webview_remove_scheme(saucer_webview *, const char *);

    size_t saucer_webview_on(saucer_webview *, saucer_webview_event, void *callback, bool clearable, void *userdata);
    void saucer_webview_once(saucer_webview *, saucer_webview_event, void *callback, void *userdata);
    void saucer_webview_off(saucer_webview *, saucer_webview_event, size_t);
    void saucer_webview_off_all(saucer_webview *, saucer_webview_event);

    void saucer_webview_register_scheme(const char *);

    // -----------------------------------------------------------------------
    // Url
    // -----------------------------------------------------------------------

    void saucer_url_free(saucer_url *);
    saucer_url *saucer_url_copy(saucer_url *);
    saucer_url *saucer_url_new_parse(const char *, int *error);
    saucer_url *saucer_url_new_from(const char *, int *error);
    saucer_url *saucer_url_new_opts(const char *scheme, const char *host, size_t *port, const char *path);
    void saucer_url_string(saucer_url *, char *, size_t *);
    void saucer_url_path(saucer_url *, char *, size_t *);
    void saucer_url_scheme(saucer_url *, char *, size_t *);
    void saucer_url_host(saucer_url *, char *, size_t *);
    bool saucer_url_port(saucer_url *, size_t *);
    void saucer_url_user(saucer_url *, char *, size_t *);
    void saucer_url_password(saucer_url *, char *, size_t *);

    // -----------------------------------------------------------------------
    // Icon / stash
    // -----------------------------------------------------------------------

    bool saucer_icon_empty(saucer_icon *);
    saucer_stash *saucer_icon_data(saucer_icon *);
    void saucer_icon_save(saucer_icon *, const char *);
    void saucer_icon_free(saucer_icon *);
    saucer_icon *saucer_icon_copy(saucer_icon *);
    saucer_icon *saucer_icon_new_from_file(const char *, int *error);
    saucer_icon *saucer_icon_new_from_stash(saucer_stash *, int *error);

    const uint8_t *saucer_stash_data(saucer_stash *);
    size_t saucer_stash_size(saucer_stash *);
    void saucer_stash_free(saucer_stash *);
    saucer_stash *saucer_stash_copy(saucer_stash *);
    saucer_stash *saucer_stash_new_from(uint8_t *, size_t);
    saucer_stash *saucer_stash_new_view(const uint8_t *, size_t);
    saucer_stash *saucer_stash_new_from_str(const char *);
    saucer_stash *saucer_stash_new_view_str(const char *);
    saucer_stash *saucer_stash_new_empty(void);

    // -----------------------------------------------------------------------
    // Scheme / permission / navigation
    // -----------------------------------------------------------------------

    void saucer_scheme_response_free(saucer_scheme_response *);
    saucer_scheme_response *saucer_scheme_response_new(saucer_stash *, const char *mime);
    void saucer_scheme_response_append_header(saucer_scheme_response *, const char *, const char *);
    void saucer_scheme_response_set_status(saucer_scheme_response *, int);

    void saucer_scheme_request_free(saucer_scheme_request *);
    saucer_scheme_request *saucer_scheme_request_copy(saucer_scheme_request *);
    saucer_url *saucer_scheme_request_url(saucer_scheme_request *);
    void saucer_scheme_request_method(saucer_scheme_request *, char *, size_t *);
    saucer_stash *saucer_scheme_request_content(saucer_scheme_request *);
    void saucer_scheme_request_headers(saucer_scheme_request *, char *, size_t *);

    void saucer_scheme_executor_free(saucer_scheme_executor *);
    saucer_scheme_executor *saucer_scheme_executor_copy(saucer_scheme_executor *);
    void saucer_scheme_executor_reject(saucer_scheme_executor *, saucer_scheme_error);
    void saucer_scheme_executor_accept(saucer_scheme_executor *, saucer_scheme_response *);

    void saucer_permission_request_free(saucer_permission_request *);
    saucer_permission_request *saucer_permission_request_copy(saucer_permission_request *);
    saucer_url *saucer_permission_request_url(saucer_permission_request *);
    saucer_permission_type saucer_permission_request_type(saucer_permission_request *);
    void saucer_permission_request_accept(saucer_permission_request *, bool);

    saucer_url *saucer_navigation_url(saucer_navigation *);
    bool saucer_navigation_new_window(saucer_navigation *);
    bool saucer_navigation_redirection(saucer_navigation *);
    bool saucer_navigation_user_initiated(saucer_navigation *);

    // -----------------------------------------------------------------------
    // Modules: desktop, pdf, loop
    // -----------------------------------------------------------------------

    saucer_picker_options *saucer_picker_options_new(void);
    void saucer_picker_options_free(saucer_picker_options *);
    void saucer_picker_options_set_initial(saucer_picker_options *, const char *);
    void saucer_picker_options_set_filters(saucer_picker_options *, const char *, size_t);

    void saucer_desktop_free(saucer_desktop *);
    saucer_desktop *saucer_desktop_new(saucer_application *);
    void saucer_desktop_mouse_position(saucer_desktop *, int *x, int *y);
    void saucer_picker_pick_file(saucer_desktop *, saucer_picker_options *, char *, size_t *, int *error);
    void saucer_picker_pick_folder(saucer_desktop *, saucer_picker_options *, char *, size_t *, int *error);
    void saucer_picker_pick_files(saucer_desktop *, saucer_picker_options *, char *, size_t *, int *error);
    void saucer_picker_save(saucer_desktop *, saucer_picker_options *, char *, size_t *, int *error);
    void saucer_desktop_open(saucer_desktop *, const char *);

    void saucer_pdf_settings_free(saucer_pdf_settings *);
    saucer_pdf_settings *saucer_pdf_settings_new(const char *);
    void saucer_pdf_settings_set_size(saucer_pdf_settings *, double w, double h);
    void saucer_pdf_settings_set_orientation(saucer_pdf_settings *, saucer_pdf_layout);
    void saucer_pdf_free(saucer_pdf *);
    saucer_pdf *saucer_pdf_new(saucer_webview *);
    void saucer_pdf_save(saucer_pdf *, saucer_pdf_settings *);

    void saucer_loop_free(saucer_loop *);
    saucer_loop *saucer_loop_new(saucer_application *);
    void saucer_loop_run(saucer_loop *);
    void saucer_loop_iteration(saucer_loop *);
    void saucer_loop_quit(saucer_loop *);

#ifdef __cplusplus
}
#endif
