cmake_minimum_required(VERSION 3.24)
project(SMK37ProWindows VERSION 1.0.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

if(MSVC)
  set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
endif()

set(VENDOR_DIR "${CMAKE_CURRENT_BINARY_DIR}/vendor")
file(MAKE_DIRECTORY "${VENDOR_DIR}")

function(download_header URL OUT_FILE)
  if(NOT EXISTS "${OUT_FILE}")
    file(DOWNLOAD "${URL}" "${OUT_FILE}" STATUS DOWNLOAD_STATUS SHOW_PROGRESS TLS_VERIFY ON)
    list(GET DOWNLOAD_STATUS 0 DOWNLOAD_CODE)
    if(NOT DOWNLOAD_CODE EQUAL 0)
      list(GET DOWNLOAD_STATUS 1 DOWNLOAD_ERROR)
      message(FATAL_ERROR "Could not download dependency: ${DOWNLOAD_ERROR}")
    endif()
  endif()
endfunction()

download_header("https://raw.githubusercontent.com/mackron/miniaudio/master/miniaudio.h" "${VENDOR_DIR}/miniaudio.h")
download_header("https://raw.githubusercontent.com/schellingb/TinySoundFont/main/tsf.h" "${VENDOR_DIR}/tsf.h")

add_executable(SMK37Pro WIN32
  src/main.cpp
  src/AudioEngine.cpp
  src/MidiInput.cpp
  src/MidiOutput.cpp
)

target_include_directories(SMK37Pro PRIVATE "${VENDOR_DIR}" "src")
target_compile_definitions(SMK37Pro PRIVATE UNICODE _UNICODE NOMINMAX)
target_link_libraries(SMK37Pro PRIVATE winmm ole32 uuid avrt user32 gdi32 gdiplus comctl32 comdlg32)

if(MSVC)
  target_compile_options(SMK37Pro PRIVATE /W4 /permissive- /EHsc /utf-8)
endif()
