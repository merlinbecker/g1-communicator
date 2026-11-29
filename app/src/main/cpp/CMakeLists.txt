cmake_minimum_required(VERSION 3.22.1)
project("g1lc3" C)

# liblc3 (Google, Apache-2.0), unverändert aus https://github.com/google/liblc3 (src/ und include/)
file(GLOB LC3_SOURCES ${CMAKE_CURRENT_SOURCE_DIR}/liblc3/*.c)

add_library(g1lc3 SHARED
        lc3_jni.c
        ${LC3_SOURCES})

target_include_directories(g1lc3 PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}/liblc3/include
        ${CMAKE_CURRENT_SOURCE_DIR}/liblc3)

target_link_libraries(g1lc3 log m)
