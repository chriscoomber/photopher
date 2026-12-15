# Triplet for the libraries Photopher ships: 64-bit Windows, DLLs, C runtime linked statically so
# the DLLs need no Visual C++ redistributable on a clean computer.
set(VCPKG_TARGET_ARCHITECTURE x64)
set(VCPKG_CRT_LINKAGE static)
set(VCPKG_LIBRARY_LINKAGE dynamic)
# Release only: the shipped files never include debug builds.
set(VCPKG_BUILD_TYPE release)

# Decode only. The libheif port already leaves every encoder and plugin out unless its feature is
# chosen; these lines say so a second time, so a later manifest change cannot add one unnoticed.
if(PORT STREQUAL "libheif")
    list(APPEND VCPKG_CMAKE_CONFIGURE_OPTIONS
        -DENABLE_PLUGIN_LOADING=OFF
        -DWITH_X265=OFF
        -DWITH_KVAZAAR=OFF
        -DWITH_EXAMPLES=OFF
        -DWITH_AOM_ENCODER=OFF
        -DWITH_JPEG_ENCODER=OFF
        -DWITH_OpenJPEG_ENCODER=OFF
        -DWITH_X264=OFF
        -DWITH_UVG266=OFF
        -DWITH_VVENC=OFF
        -DWITH_SvtEnc=OFF
        -DWITH_RAV1E=OFF
        -DWITH_FFMPEG_DECODER=OFF
    )
endif()
