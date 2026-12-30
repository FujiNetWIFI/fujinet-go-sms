/*
 * jni_bridge -- online.fujinet.go.sms.core.Native, over smssession.h
 * and display.h. No behaviour lives here beyond marshalling and one lock.
 *
 * The lock: starting and stopping the machine takes it alone; a call that
 * needs the machine takes it shared and gives up when it cannot have it at
 * once, so the UI thread never waits for a start.
 *
 * Copyright (C) 2026 Thomas Cherryhomes
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#include <android/log.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <sys/system_properties.h>

#include <atomic>
#include <cstdio>
#include <cstdlib>
#include <mutex>
#include <shared_mutex>
#include <string>
#include <vector>

extern "C" {
#include "fujinet_cart.h"
#include "smssession.h"
extern int sms_cart_patience_us;               // sms/fujinet_cart.c: an atomic there
}
#include "android_pads.h"
#include "audio_android.h"
#include "display.h"

#define FN(ret, name) \
  extern "C" JNIEXPORT ret JNICALL Java_online_fujinet_go_sms_core_Native_##name

namespace {

smssession* g = nullptr;             // made once, never freed
std::shared_timed_mutex g_machine;

struct Machine {                       // the machine is there and stays there
  std::shared_lock<std::shared_timed_mutex> lock{g_machine, std::try_to_lock};
  explicit operator bool() const { return g && lock.owns_lock() && smssession_is_running(g); }
};

std::string Str(JNIEnv* env, jstring s) {
  if (!s) return "";
  const char* c = env->GetStringUTFChars(s, nullptr);
  std::string r(c ? c : "");
  if (c) env->ReleaseStringUTFChars(s, c);
  return r;
}

// Not NewStringUTF: it aborts on bytes that are not UTF-8, and a log or a file
// name can hold any.
jstring JStr(JNIEnv* env, const std::string& s) {
  std::u16string out;
  out.reserve(s.size());
  for (size_t i = 0; i < s.size();) {
    const auto c = static_cast<unsigned char>(s[i]);
    const int n = c < 0x80 ? 1 : (c >> 5) == 6 ? 2 : (c >> 4) == 14 ? 3 : (c >> 3) == 30 ? 4 : 0;
    uint32_t cp = n == 1 ? c : n ? c & (0x7F >> n) : 0;
    bool ok = n && i + n <= s.size();
    for (int k = 1; ok && k < n; ++k) {
      const auto d = static_cast<unsigned char>(s[i + k]);
      ok = (d & 0xC0) == 0x80;
      cp = cp << 6 | (d & 0x3F);
    }
    if (!ok || cp > 0x10FFFF) { out.push_back(0xFFFD); ++i; continue; }
    if (cp >= 0x10000) {
      out.push_back(static_cast<char16_t>(0xD800 + ((cp - 0x10000) >> 10)));
      out.push_back(static_cast<char16_t>(0xDC00 + ((cp - 0x10000) & 0x3FF)));
    } else out.push_back(static_cast<char16_t>(cp));
    i += n;
  }
  return env->NewString(reinterpret_cast<const jchar*>(out.data()), static_cast<jsize>(out.size()));
}
jstring JStr(JNIEnv* env, const char* s) { return s ? JStr(env, std::string(s)) : nullptr; }

jboolean B(bool v) { return v ? JNI_TRUE : JNI_FALSE; }

}  // namespace

/* ---- lifecycle (on the session's worker thread) ----------------------------- */

FN(jboolean, create)(JNIEnv* env, jobject, jstring config_dir, jstring data_dir) {
  if (g) return JNI_TRUE;
  const std::string config = Str(env, config_dir), data = Str(env, data_dir);
  smssession_paths paths{};
  paths.config_dir = config.c_str();
  paths.data_dir = data.c_str();
  paths.fujinet_lib = "libfujinet.so";            // the app's own, by the linker's search
  g = smssession_new(&paths);
  if (g) {
    display::SetOptions(smssession_get_int(g, "smooth", 0), smssession_get_int(g, "aspect", 0) == 0);
    AudioSetVolume(smssession_get_int(g, "volume", 100));
    display::Start(g);
  }
  return B(g);
}

namespace {
bool Start() {
  // for measuring: adb shell setprop debug.sms.patience 0, then start the app
  char us[PROP_VALUE_MAX] = "";
  if (__system_property_get("debug.sms.patience", us) > 0) sms_cart_patience_us = std::atoi(us);
  display::MachineStarting();
  if (smssession_start(g, nullptr) == 0) return true;
  display::MachineStopped();
  smssession_stop(g);
  return false;
}
void Stop() {
  smssession_stop(g);
  display::MachineStopped();
}
}  // namespace

FN(jboolean, start)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  return B(g && (smssession_is_running(g) || Start()));
}
/* What the settings say now: a power cycle, or a new start for FujiNet's. */
FN(jboolean, restart)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  if (!g) return JNI_FALSE;
  if (!smssession_is_running(g)) return B(Start());
  return B(smssession_restart(g) == 0);
}
/* A cartridge file into the slot, and the console off and on; "" is CONFIG. */
FN(jboolean, insert)(JNIEnv* env, jobject, jstring path) {
  const std::string file = Str(env, path);
  const std::unique_lock lock(g_machine);
  if (!g || !smssession_is_running(g)) return JNI_FALSE;
  return B((file.empty() ? smssession_reset_to_config(g) : smssession_load_cart(g, file.c_str())) == 0);
}
FN(void, stop)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  if (!g) return;
  Stop();
  smssession_settings_flush(g);
}

FN(jboolean, isRunning)(JNIEnv*, jobject) { return B(g && smssession_is_running(g)); }
FN(jstring, lastError)(JNIEnv* env, jobject) { return JStr(env, g ? smssession_last_error(g) : "no session"); }

/* The console's /RESET line: an opened cartridge starts over, FujiNet's goes to CONFIG. */
FN(void, softReset)(JNIEnv*, jobject) { if (const Machine m; m) smssession_soft_reset(g); }

/* What this is as a cartridge, with a .cfg's mapper or "": null when it can be
 * one, else why not. */
FN(jstring, cartProblem)(JNIEnv* env, jobject, jbyteArray image, jstring mapper) {
  const jsize n = env->GetArrayLength(image);
  std::vector<uint8_t> bytes(static_cast<size_t>(n));
  env->GetByteArrayRegion(image, 0, n, reinterpret_cast<jbyte*>(bytes.data()));
  const std::string want = Str(env, mapper);
  char why[256] = "";
  if (sms_cart_check_image(bytes.data(), static_cast<uint32_t>(n), want.empty() ? nullptr : want.c_str(), why, sizeof why))
    return nullptr;
  return JStr(env, why);
}

/* ---- the consoles ------------------------------------------------------------- */

FN(jstring, consoleName)(JNIEnv* env, jobject, jint console) { return JStr(env, sms_console_name(console)); }
/* Bit 0 PAL, 1 a BIOS socket, 2 a second button, 3 FM sound, 4 FM as an extra. */
FN(jint, consoleHas)(JNIEnv*, jobject, jint console) {
  return (sms_console_is_pal(console) ? 1 : 0) | (sms_console_has_bios_socket(console) ? 2 : 0) |
         (sms_console_has_reset_button(console) ? 4 : 0) | (sms_console_has_fm(console) ? 8 : 0) |
         (console == SMS_CONSOLE_MARK3 ? 16 : 0);
}
/* The running one, which the setting can be ahead of. */
FN(jint, console)(JNIEnv*, jobject) { return g ? smssession_console(g) : 0; }

/* ---- BIOS and instrument files: the custom one is the last ---------------------- */

FN(jint, biosCount)(JNIEnv*, jobject) { return smssession_bios_count() + 1; }
FN(jstring, biosName)(JNIEnv* env, jobject, jint i) {
  const sms_bios_info* b = smssession_bios_info(i);
  return JStr(env, b ? b->name : nullptr);
}
FN(jstring, biosTitle)(JNIEnv* env, jobject, jint i) {
  const sms_bios_info* b = smssession_bios_info(i);
  return JStr(env, b ? b->desc : nullptr);
}
FN(jstring, biosFile)(JNIEnv* env, jobject, jint i) {
  const sms_bios_info* b = smssession_bios_info(i);
  return JStr(env, b && g ? std::string(smssession_roms_path(g)) + "/" + b->file : std::string());
}
/* A bit for each console it fits; none for the instruments. */
FN(jint, biosConsoles)(JNIEnv*, jobject, jint i) {
  const sms_bios_info* b = smssession_bios_info(i);
  return b ? static_cast<jint>(b->consoles) : 0;
}
FN(jboolean, biosAvailable)(JNIEnv*, jobject, jint i) { return B(g && smssession_bios_available(g, i)); }
FN(jstring, consoleBios)(JNIEnv* env, jobject, jint console) { return JStr(env, g ? smssession_console_bios(g, console) : ""); }
FN(void, setConsoleBios)(JNIEnv* env, jobject, jint console, jstring name) {
  if (g) smssession_set_console_bios(g, console, Str(env, name).c_str());
}
/* Known by size and CRC-32, whatever it is called. */
FN(jboolean, isBios)(JNIEnv* env, jobject, jstring path) { return B(smssession_media_is_bios(Str(env, path).c_str())); }
/* A line for the user, "+" before it when something was imported. */
FN(jstring, biosImport)(JNIEnv* env, jobject, jstring path) {
  char msg[512] = "";
  const bool ok = g && smssession_import_bios(g, Str(env, path).c_str(), msg, sizeof msg) >= 0;
  return JStr(env, (ok ? "+" : "-") + std::string(msg));
}

/* ---- picture and sound ------------------------------------------------------- */

FN(void, setSurface)(JNIEnv* env, jobject, jobject surface) {
  display::SetWindow(surface ? ANativeWindow_fromSurface(env, surface) : nullptr);
}
FN(void, setSurfaceSize)(JNIEnv*, jobject, jint w, jint h) { display::SetSize(w, h); }
FN(void, setDisplayOptions)(JNIEnv*, jobject, jboolean smooth, jboolean aspect) {
  if (g) {
    smssession_set_int(g, "smooth", smooth ? 1 : 0);
    smssession_set_int(g, "aspect", aspect ? 0 : 1);
  }
  display::SetOptions(smooth, aspect);
}
FN(void, setVisible)(JNIEnv*, jobject, jboolean on) { display::SetVisible(on); }
FN(jstring, report)(JNIEnv* env, jobject) { return JStr(env, g ? display::Report() : ""); }
FN(jlong, frameCount)(JNIEnv*, jobject) { return g ? static_cast<jlong>(smssession_frame_count(g)) : 0; }
FN(jintArray, screenshot)(JNIEnv* env, jobject) {
  if (!g) return nullptr;
  std::vector<uint32_t> px(SMSSESSION_FB_WIDTH * SMSSESSION_FB_MAX_HEIGHT);
  uint64_t serial = 0;
  int lines = 0;
  if (!smssession_copy_frame(g, px.data(), &lines, &serial)) return nullptr;
  const jsize n = SMSSESSION_FB_WIDTH * lines;
  for (auto& p : px) p |= 0xFF000000u;
  jintArray out = env->NewIntArray(n);
  if (out) env->SetIntArrayRegion(out, 0, n, reinterpret_cast<const jint*>(px.data()));
  return out;
}
FN(void, setVolume)(JNIEnv*, jobject, jint percent) {
  if (g) smssession_set_int(g, "volume", percent);
  AudioSetVolume(percent);
}
FN(void, setGain)(JNIEnv*, jobject, jfloat gain) { AudioSetGain(gain); }

/* ---- settings ------------------------------------------------------------------ */

FN(jint, getInt)(JNIEnv* env, jobject, jstring key, jint def) {
  return g ? smssession_get_int(g, Str(env, key).c_str(), def) : def;
}
FN(void, setInt)(JNIEnv* env, jobject, jstring key, jint value) {
  if (g) smssession_set_int(g, Str(env, key).c_str(), value);
}
FN(jstring, getStr)(JNIEnv* env, jobject, jstring key, jstring def) {
  const std::string d = Str(env, def);
  return JStr(env, g ? smssession_get_str(g, Str(env, key).c_str(), d.c_str()) : d.c_str());
}
FN(void, setStr)(JNIEnv* env, jobject, jstring key, jstring value) {
  if (g) smssession_set_str(g, Str(env, key).c_str(), Str(env, value).c_str());
}
FN(void, flush)(JNIEnv*, jobject) { if (g) smssession_settings_flush(g); }

/* ---- input ---------------------------------------------------------------------- */

FN(void, press)(JNIEnv*, jobject, jint target, jboolean down) { if (g) smssession_press(g, target, down); }
/* All that touch and a remote hold for a player: bit n is sms_action n. */
FN(void, hold)(JNIEnv*, jobject, jint player, jint mask) {
  if (!g) return;
  smssession_pointer_set(g, player, static_cast<unsigned>(mask));
}
FN(void, releaseAll)(JNIEnv*, jobject) {
  if (!g) return;
  smssession_release_all(g);
  for (int p = 0; p < SMS_PLAYERS; ++p) smssession_pointer_set(g, p, 0);
}
FN(void, setAnalog)(JNIEnv*, jobject, jboolean on) { if (g) smssession_set_analog(g, on); }

/* What the controllers' art follows, in one call: the two players' held masks,
 * the console's buttons', the pad generation, running, the cartridge's CRC and
 * the FujiNet link. */
FN(void, controls)(JNIEnv* env, jobject, jintArray out) {
  jint v[7] = {};
  if (g) {
    for (int p = 0; p < SMS_PLAYERS; ++p) v[p] = static_cast<jint>(smssession_buttons_held(g, p));
    for (int b = 0; b < SMS_SW_COUNT; ++b) v[2] |= smssession_switch_held(g, b) ? 1 << b : 0;
    v[3] = static_cast<jint>(smssession_gamepad_generation(g));
    v[6] = -1;
    if (const Machine m; m) {
      v[4] = 1;
      v[5] = static_cast<jint>(smssession_cart_crc(g));
      v[6] = smssession_fujinet_link(g);
    }
  }
  env->SetIntArrayRegion(out, 0, 7, v);
}
FN(jboolean, key)(JNIEnv*, jobject, jint keysym, jboolean down, jboolean ctrl) {
  if (!g || (ctrl && down)) return JNI_FALSE;
  const auto sym = static_cast<uint32_t>(keysym);
  if (const int act = smssession_key_sysaction(g, sym); act >= 0) {
    if (down && act != SMS_SYSACT_DEBUG_STOP) smssession_sysaction_post(g, act);
    return B(act != SMS_SYSACT_DEBUG_STOP);
  }
  return B(smssession_key(g, sym, down));
}

FN(jint, keysymFromEvdev)(JNIEnv*, jobject, jint code) {
  return static_cast<jint>(smssession_keysym_from_evdev(static_cast<unsigned>(code)));
}
FN(jstring, keysymName)(JNIEnv* env, jobject, jint keysym) {
  char name[64] = "";
  smssession_keysym_name(static_cast<uint32_t>(keysym), name, sizeof name);
  return JStr(env, name);
}
FN(jboolean, keyReserved)(JNIEnv*, jobject, jint keysym) {
  return B(keysym == SMS_KEYSYM_F9 || keysym == SMS_KEYSYM_F11 || keysym == SMS_KEYSYM_F12);
}

/* ---- bindings --------------------------------------------------------------------- */

FN(jstring, targetName)(JNIEnv* env, jobject, jint target) { return JStr(env, sms_target_name(target)); }
FN(jint, bindingKey)(JNIEnv*, jobject, jint target) {
  return g ? static_cast<jint>(smssession_binding_get(g, target).keysym) : 0;
}
FN(jint, bindingButton)(JNIEnv*, jobject, jint target) {
  return g ? smssession_binding_get(g, target).button : SMS_PAD_BTN_NONE;
}
/* Both answer with the control it was taken from, or "". */
FN(jstring, bindKey)(JNIEnv* env, jobject, jint target, jint keysym) {
  char stolen[128] = "";
  if (g) smssession_binding_set_key(g, target, static_cast<uint32_t>(keysym), stolen, sizeof stolen);
  return JStr(env, stolen);
}
FN(jstring, bindButton)(JNIEnv* env, jobject, jint target, jint button) {
  char stolen[128] = "";
  if (g) smssession_binding_set_button(g, target, button, stolen, sizeof stolen);
  return JStr(env, stolen);
}
FN(void, bindingClear)(JNIEnv*, jobject, jint target) {
  if (!g) return;
  smssession_binding_set_key(g, target, 0, nullptr, 0);
  smssession_binding_set_button(g, target, SMS_PAD_BTN_NONE, nullptr, 0);
}
FN(void, bindingsReset)(JNIEnv*, jobject) { if (g) smssession_bindings_reset(g); }
FN(jstring, padButtonName)(JNIEnv* env, jobject, jint button) { return JStr(env, sms_pad_button_name(button)); }

/* ---- gamepads ---------------------------------------------------------------------- */

FN(void, padAdded)(JNIEnv* env, jobject, jint device, jstring name, jstring descriptor, jboolean mapped) {
  android_pads::Added(device, Str(env, name), Str(env, descriptor), mapped);
}
FN(void, padRemoved)(JNIEnv*, jobject, jint device) { android_pads::Removed(device); }
FN(void, padButton)(JNIEnv*, jobject, jint device, jint button, jboolean down) {
  android_pads::Button(device, button, down);
}
FN(void, padAxes)(JNIEnv* env, jobject, jint device, jfloatArray axes) {
  float v[8] = {};
  env->GetFloatArrayRegion(axes, 0, 8, v);
  android_pads::Axes(device, v);
}
FN(void, padsRelease)(JNIEnv*, jobject) { android_pads::ReleaseAll(); }

FN(jint, padCount)(JNIEnv*, jobject) { const Machine m; return m ? smssession_gamepad_count(g) : 0; }
FN(jstring, padName)(JNIEnv* env, jobject, jint i) {
  char name[128] = "";
  if (const Machine m; m) smssession_gamepad_name(g, i, name, sizeof name);
  return JStr(env, name);
}
FN(void, padAssign)(JNIEnv*, jobject, jint i, jint port) { if (const Machine m; m) smssession_gamepad_assign(g, i, port); }
FN(jint, padAssignment)(JNIEnv*, jobject, jint i) { const Machine m; return m ? smssession_gamepad_assignment(g, i) : -1; }
FN(jint, padPort)(JNIEnv*, jobject, jint i) { const Machine m; return m ? smssession_gamepad_effective_port(g, i) : -1; }
FN(jstring, padEvent)(JNIEnv* env, jobject) {
  char text[160] = "";
  if (g) smssession_gamepad_last_event(g, text, sizeof text);
  return JStr(env, text);
}
FN(void, captureBegin)(JNIEnv*, jobject) { if (const Machine m; m) smssession_gamepad_capture_begin(g); }
FN(void, captureCancel)(JNIEnv*, jobject) { if (const Machine m; m) smssession_gamepad_capture_cancel(g); }
/* The captured button, or -2 while there is none. */
FN(jint, capturePoll)(JNIEnv*, jobject) {
  int button = -2;
  if (const Machine m; m && !smssession_gamepad_capture_poll(g, &button)) button = -2;
  return button;
}

/* The system actions that a key or a pad's button asked for: bit n is
 * sms_sysaction n. */
FN(jint, takeSysaction)(JNIEnv*, jobject) {
  jint asked = 0;
  for (int act = 0; g && smssession_sysaction_take(g, &act);) asked |= 1 << act;
  return asked;
}

/* ---- FujiNet -------------------------------------------------------------------------- */

FN(jboolean, fujinetRunning)(JNIEnv*, jobject) { return B(g && smssession_fujinet_running(g)); }
FN(jboolean, fujinetExternal)(JNIEnv*, jobject) { return B(g && smssession_fujinet_external(g)); }
FN(jstring, fujinetEndpoint)(JNIEnv* env, jobject) { return JStr(env, g ? smssession_boip_endpoint(g) : ""); }
FN(jstring, webUiUrl)(JNIEnv* env, jobject) { return JStr(env, g ? smssession_fujinet_webui_url(g) : ""); }
FN(jstring, fujinetLog)(JNIEnv* env, jobject) {
  std::vector<char> text(256 * 1024);
  if (g) smssession_fujinet_copy_log(g, text.data(), static_cast<int>(text.size()));
  return JStr(env, text.data());
}
FN(jboolean, fujinetRestart)(JNIEnv*, jobject) {
  const std::shared_lock lock(g_machine);
  return B(g && smssession_fujinet_restart(g) == 0);
}
/* FujiNet's own web page restarts it by ending it. */
FN(jboolean, fujinetEnded)(JNIEnv*, jobject) { const Machine m; return B(m && smssession_fujinet_ended(g)); }
FN(jboolean, validHostPort)(JNIEnv* env, jobject, jstring text) {
  char host[80];
  int port;
  return B(smssession_parse_hostport(Str(env, text).c_str(), host, sizeof host, &port) == 0);
}
