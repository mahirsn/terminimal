# Termux's PTY bridge (terminal-emulator v0.118.3, Apache-2.0), rebuilt so the
# library is 16 KB page aligned. The upstream AAR ships a 4 KB aligned copy.
cmake_minimum_required(VERSION 3.22)
project(termux C)
add_library(termux SHARED termux.c)
target_compile_options(termux PRIVATE -std=c11 -Wall -Wextra -Os -fno-stack-protector)
target_link_options(termux PRIVATE -Wl,--gc-sections -Wl,-z,max-page-size=16384)
