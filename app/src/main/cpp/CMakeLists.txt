cmake_minimum_required(VERSION 3.22.1)
project("lunar_daemon")
add_library(lunar_daemon SHARED main.cpp)
target_link_libraries(lunar_daemon log)
