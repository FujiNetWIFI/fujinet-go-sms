# libsms.so -- the Sega Master System, the FujiNet cartridge and the
# desktop's session layer (all staged into ../cpp-generated/sms by
# tools/core/stage-core.sh), plus the Android files here that stand in for the
# desktop's SDL audio device, SDL gamepads and debugger, and draw the picture.

cmake_minimum_required(VERSION 3.22.1)
project(sms C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# AGP's debug build is -O0 unless told otherwise, and an unoptimised core
# makes every timing measured on it worthless. Before any target.
add_compile_options($<IF:$<CONFIG:Debug>,-O2,-O3>)
add_link_options(-Wl,-z,max-page-size=16384 -Wl,--gc-sections)
add_compile_options(-ffunction-sections -fdata-sections -fvisibility=hidden)

set(GEN "${CMAKE_CURRENT_SOURCE_DIR}/../cpp-generated/sms")
set(CORE "${GEN}/core")
if(NOT EXISTS "${GEN}/.source-info")
  message(FATAL_ERROR "${GEN} is not staged: run tools/core/stage-core.sh")
endif()
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${GEN}/.source-info")

# ---- the desktop's list (core/CMakeLists.txt) less audio_sdl.c, the debugger
# and the Help. gamepad_sdl.c is compiled over compat/SDL3/.
set(EMU "${CORE}/sms")
set(FUJI "${EMU}/fuji-generated")
set(SESSION "${CORE}/src")
find_package(oboe REQUIRED CONFIG)
add_library(sms SHARED
  "${EMU}/machine.c" "${EMU}/vdp.c" "${EMU}/psg.c" "${EMU}/host.c"
  "${EMU}/fujinet_cart.c" "${EMU}/fujitcp_host.c" "${EMU}/fm_ym2413.cpp"
  "${EMU}/ymfm/ymfm_opl.cpp" "${EMU}/ymfm/ymfm_adpcm.cpp" "${EMU}/ymfm/ymfm_pcm.cpp"
  "${FUJI}/fujimail.c" "${FUJI}/fujibus.c" "${FUJI}/fuji_crc.c"
  "${FUJI}/smsmap.c" "${FUJI}/smsmap_db.c" "${FUJI}/fuji_load.c"
  "${SESSION}/bindings.c" "${SESSION}/controls.c" "${SESSION}/fujinet_runtime.c"
  "${SESSION}/gamepad_sdl.c" "${SESSION}/hid_keys.c" "${SESSION}/input.c"
  "${SESSION}/media.c" "${SESSION}/pad_assign.c" "${SESSION}/paths.c"
  "${SESSION}/roms.c" "${SESSION}/session.c" "${SESSION}/settings.c"
  "${GEN}/generated/roms_embedded.c"
  android_pads.cpp audio_android.cpp debug_none.c display.cpp jni_bridge.cpp)
# the cartridge firmware reads its images through wider types, as the desktop
# builds it
set_source_files_properties(
  "${FUJI}/smsmap.c" "${FUJI}/smsmap_db.c" "${FUJI}/fuji_load.c" "${EMU}/fujinet_cart.c"
  PROPERTIES COMPILE_OPTIONS -fno-strict-aliasing)
target_compile_definitions(sms PRIVATE _GNU_SOURCE _DEFAULT_SOURCE)
target_include_directories(sms PRIVATE
  "${CMAKE_CURRENT_SOURCE_DIR}" "${CMAKE_CURRENT_SOURCE_DIR}/audio"
  "${CMAKE_CURRENT_SOURCE_DIR}/compat" "${CORE}/include" "${SESSION}" "${EMU}"
  "${CORE}/debugger" "${FUJI}")
target_link_libraries(sms PRIVATE
  oboe::oboe android log EGL GLESv2 dl m)
# the machine's inner loop calls across files once per CPU cycle
target_compile_options(sms PRIVATE -flto)
target_link_options(sms PRIVATE -flto)
