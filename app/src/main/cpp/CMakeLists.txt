cmake_minimum_required(VERSION 3.22.1)
project("smk37audio" LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)

# 1. Google Oboe (Ultra-low latency audio on Android)
FetchContent_Declare(
    oboe
    GIT_REPOSITORY https://github.com/google/oboe.git
    GIT_TAG        1.9.0
    GIT_SHALLOW    TRUE
)
FetchContent_MakeAvailable(oboe)

# 2. TinySoundFont (Single-header SF2 synthesizer)
set(TSF_DIR "${CMAKE_BINARY_DIR}/_deps/tinysoundfont")
file(MAKE_DIRECTORY "${TSF_DIR}")
set(TSF_HEADER "${TSF_DIR}/tsf.h")

if(NOT EXISTS "${TSF_HEADER}")
    message(STATUS "Downloading TinySoundFont (tsf.h)...")
    file(DOWNLOAD
        "https://raw.githubusercontent.com/schellingb/TinySoundFont/master/tsf.h"
        "${TSF_HEADER}"
        TLS_VERIFY ON
        STATUS DOWNLOAD_STATUS
    )
    list(GET DOWNLOAD_STATUS 0 STATUS_CODE)
    if(NOT STATUS_CODE EQUAL 0)
        message(FATAL_ERROR "Failed to download tsf.h: ${DOWNLOAD_STATUS}")
    endif()
endif()

add_library(
    smk37audio
    SHARED
    AudioEngine.cpp
    WavLoader.cpp
    native-lib.cpp
)

# NDK r28+ emits 16 KiB-aligned ELF segments by default. Keep the linker
# contract explicit so packaged native libraries also satisfy Android 15+
# devices using 16 KiB memory pages.
target_link_options(
    smk37audio
    PRIVATE
    "-Wl,-z,max-page-size=16384"
    "-Wl,-z,common-page-size=16384"
)

target_include_directories(
    smk37audio
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${TSF_DIR}
)

find_library(log-lib log)

target_link_libraries(
    smk37audio
    oboe
    ${log-lib}
)
