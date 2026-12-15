# Triplet for the development-only HEIC maker build (never shipped). Same linkage as the shipped
# triplet, but libheif gets the kvazaar encoder built in.
set(VCPKG_TARGET_ARCHITECTURE x64)
set(VCPKG_CRT_LINKAGE static)
set(VCPKG_LIBRARY_LINKAGE dynamic)
set(VCPKG_BUILD_TYPE release)

if(PORT STREQUAL "libheif")
    list(APPEND VCPKG_CMAKE_CONFIGURE_OPTIONS
        -DWITH_KVAZAAR=ON
        -DWITH_X265=OFF
        -DENABLE_PLUGIN_LOADING=OFF
        -DWITH_EXAMPLES=OFF
    )
endif()
