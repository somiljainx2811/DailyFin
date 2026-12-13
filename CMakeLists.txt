cmake_minimum_required(VERSION 3.20)
project(fincore CXX)

add_library(fincore INTERFACE)
target_include_directories(fincore INTERFACE src)
target_compile_features(fincore INTERFACE cxx_std_17)

if(NOT ANDROID)
    enable_testing()
    add_executable(test_core tests/test_core.cpp)
    target_link_libraries(test_core PRIVATE fincore)
    add_test(NAME core COMMAND test_core)
endif()
