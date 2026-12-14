cmake_minimum_required(VERSION 3.22.1)
project("autocar_native")

add_library(
    autocar_native
    SHARED
    native-lib.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    autocar_native
    ${log-lib}
)
