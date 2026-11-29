cmake_minimum_required(VERSION 3.22.1)
project(androidlame C)

file(GLOB LAME_SOURCES ${CMAKE_CURRENT_SOURCE_DIR}/libmp3lame/*.c)

add_library(androidlame SHARED AndroidLame.c ${LAME_SOURCES})
target_include_directories(androidlame PRIVATE ${CMAKE_CURRENT_SOURCE_DIR} ${CMAKE_CURRENT_SOURCE_DIR}/libmp3lame)
target_compile_definitions(androidlame PRIVATE STDC_HEADERS)
target_compile_options(androidlame PRIVATE "SHELL:-include stdint.h" -O2 -w)
target_link_libraries(androidlame log)
target_link_options(androidlame PRIVATE -Wl,-z,max-page-size=16384)
