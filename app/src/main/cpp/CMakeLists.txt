cmake_minimum_required(VERSION 3.22.1)

project("morpho")

# wasm3 library
add_library(m3 STATIC
    wasm3_src/source/m3_api_libc.c
    wasm3_src/source/m3_api_wasi.c
    wasm3_src/source/m3_api_uvwasi.c
    wasm3_src/source/m3_api_meta_wasi.c
    wasm3_src/source/m3_api_tracer.c
    wasm3_src/source/m3_bind.c
    wasm3_src/source/m3_code.c
    wasm3_src/source/m3_compile.c
    wasm3_src/source/m3_core.c
    wasm3_src/source/m3_env.c
    wasm3_src/source/m3_exec.c
    wasm3_src/source/m3_function.c
    wasm3_src/source/m3_info.c
    wasm3_src/source/m3_module.c
    wasm3_src/source/m3_parse.c
)

target_include_directories(m3 PUBLIC wasm3_src/source)

add_library(morpho SHARED 
            morpho-native.cpp
            morpho-compiler.cpp
            morpho-bytecode.cpp
            morpho-optimizer.cpp
            morpho-json-parser.cpp
            morpho_mmap.cpp
            morpho_renderer.cpp
            morpho_hardware_renderer.cpp
            morpho_scheduler.cpp
            morpho_wasm.cpp)

find_library(log-lib log)

target_link_libraries(morpho m3 ${log-lib})
