cmake_minimum_required(VERSION 3.22)
project(survival_native_dp C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# Fast arm64 variant: dotprod kernels are compiled in. NativeLib loads this
# library only when /proc/cpuinfo advertises ASIMD dot product support, so the
# baseline library remains the safe default for every device.
# Static libraries keep this self-contained: no SONAME clashes with the
# baseline libllama/libggml set shipped in the same APK.
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_LTO OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_CPU_ARM_ARCH "armv8.2-a+fp16+dotprod" CACHE STRING "" FORCE)

if (NOT LLAMA_DIR)
    message(FATAL_ERROR "LLAMA_DIR must point at the llama.cpp checkout")
endif()
add_subdirectory(${LLAMA_DIR} llama.cpp EXCLUDE_FROM_ALL)

add_library(survival_native_dp SHARED ../survival_native.cpp)
find_library(log_lib log)
target_link_libraries(survival_native_dp PRIVATE llama ${log_lib})
