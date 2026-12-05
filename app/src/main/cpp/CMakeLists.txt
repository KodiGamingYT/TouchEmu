cmake_minimum_required(VERSION 3.22.1)
project("touchemu-qemu")

add_library(
    touchemu-qemu
    SHARED
    qemu_bridge.cpp
)

find_library(log-lib log)
find_library(android-lib android)

target_link_libraries(
    touchemu-qemu
    ${log-lib}${android-lib}
)
