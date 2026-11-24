cmake_minimum_required(VERSION 3.22)
project(survival_native C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# llama.cpp (submodule)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_LTO OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
# NDK default is armv8-a (no FP16); +fp16 gives the vectorized FP16 loads in llamafile/sgemm.cpp
# armv7 keeps the default arch (fp16 march breaks its NEON polyfills).
if (CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
    set(GGML_CPU_ARM_ARCH "armv8.2-a+fp16" CACHE STRING "" FORCE)
else()
    # clear stale values from earlier configures; armv7 needs the default arch
    set(GGML_CPU_ARM_ARCH "" CACHE STRING "" FORCE)
endif()
add_subdirectory(../../../../llama.cpp llama.cpp EXCLUDE_FROM_ALL)

add_library(survival_native SHARED survival_native.cpp)
find_library(log_lib log)
target_link_libraries(survival_native PRIVATE llama ${log_lib})
