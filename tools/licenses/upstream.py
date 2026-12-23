"""Where the license files are of the libraries that ship without them, or with an incomplete one.

Only official repositories, at the tag of the version. `{v}` is the version of the library. Where a repository has no tag
for a version, the address names a commit and the comment says why.
"""
import re

GITHUB = "https://raw.githubusercontent.com/"
KOTLIN = "JetBrains/kotlin/v{v}/license/"

APACHE = "https://www.apache.org/licenses/LICENSE-2.0.txt"

# AndroidX publishes from one repository without a tag for each library. Its license file did not change since 2019.
ANDROIDX = "androidx/androidx/4e64160870c4c38395c2bd8997088991e94295f6/LICENSE.txt"
# The components of Firebase have a version each and no tag each. The file did not change since 2018.
FIREBASE = "firebase/firebase-android-sdk/00d46269f1ef9ce0f1dd69ab727137a84332d85c/LICENSE"
# The repackaged Protocol Buffers of AndroidX: the file of the jar has no copyright line. The one of the project is the
# same in every version from 3.21 to 36.1.
PROTOBUF = "protocolbuffers/protobuf/v28.2/LICENSE"

# The first pattern that matches counts.
LIBRARIES = [
    # libyuv is a part of it. The POM names its license, the file is only in the repository of libyuv.
    (r"androidx\.camera:camera-core", [
        "https://chromium.googlesource.com/libyuv/libyuv/+/df421b2dbd71fc5705182bcb066590ee47f5f9be/LICENSE?format=TEXT",
    ]),
    (r"androidx\..*external-protobuf", [PROTOBUF]),
    (r"androidx\.", [ANDROIDX]),
    # One file for all of them, some with version numbers of their own.
    (r"org\.jetbrains\.(compose|androidx)\.", ["JetBrains/compose-multiplatform/v1.13.0/LICENSE.txt"]),
    (r"org\.jetbrains\.kotlin:", [KOTLIN + "LICENSE.txt", KOTLIN + "NOTICE.txt"]),
    (r"org\.jetbrains\.kotlinx:kotlinx-coroutines", [
        "Kotlin/kotlinx.coroutines/{v}/LICENSE.txt", "Kotlin/kotlinx.coroutines/{v}/license/NOTICE.txt",
    ]),
    (r"org\.jetbrains\.kotlinx:kotlinx-serialization", [
        "Kotlin/kotlinx.serialization/v{v}/LICENSE.txt", "Kotlin/kotlinx.serialization/v{v}/license/NOTICE.txt",
    ]),
    (r"org\.jetbrains\.kotlinx:kotlinx-io", ["Kotlin/kotlinx-io/{v}/LICENSE", "Kotlin/kotlinx-io/{v}/NOTICE"]),
    (r"org\.jetbrains\.kotlinx:atomicfu", [
        "Kotlin/kotlinx-atomicfu/{v}/LICENSE.txt", "Kotlin/kotlinx-atomicfu/{v}/license/NOTICE.txt",
    ]),
    (r"org\.jetbrains:annotations", ["JetBrains/java-annotations/{v}/LICENSE.txt"]),
    # Tags have a fourth number. The file did not change since 2014.
    (r"org\.jetbrains:markdown", ["JetBrains/markdown/7524a3cc255b12cba3fd25eb46a5423f5626fb28/LICENSE"]),
    (r"io\.ktor:", ["ktorio/ktor/{v}/LICENSE"]),
    (r"io\.coil-kt\.coil3:", ["coil-kt/coil/{v}/LICENSE.txt"]),
    (r"io\.insert-koin:", ["InsertKoinIO/koin/{v}/LICENSE"]),
    (r"com\.squareup\.okhttp3:", ["square/okhttp/parent-{v}/LICENSE.txt"]),
    (r"com\.squareup\.okio:", ["square/okio/parent-{v}/LICENSE.txt"]),
    (r"co\.touchlab:kermit", ["touchlab/Kermit/{v}/LICENSE.txt"]),
    (r"co\.touchlab:stately", ["touchlab/Stately/{v}/LICENSE.txt"]),
    (r"com\.google\.accompanist:", ["google/accompanist/v{v}/LICENSE"]),
    (r"com\.google\.auto\.value:", ["google/auto/auto-value-{v}/LICENSE.txt"]),
    (r"com\.google\.dagger:", ["google/dagger/dagger-{v}/LICENSE.txt"]),
    (r"com\.google\.errorprone:", ["google/error-prone/v{v}/COPYING"]),
    (r"com\.google\.guava:failureaccess", ["google/guava/failureaccess-v{v}/LICENSE"]),
    # An empty library: its version is no version of Guava.
    (r"com\.google\.guava:listenablefuture", ["google/guava/v33.2.1/LICENSE"]),
    (r"com\.google\.(firebase|android\.datatransport):", [FIREBASE]),
    (r"dev\.drewhamilton\.poko:", ["drewhamilton/Poko/{v}/LICENSE"]),
    (r"org\.jspecify:", ["jspecify/jspecify/v{v}/LICENSE"]),
    (r"winnow$", ["winnow-rs/winnow/v{v}/COPYRIGHT"]),
    (r"uniffi", ["mozilla/uniffi-rs/v{v}/LICENSE"]),
]

# Code of others inside a library, which its own license file does not say: library, name, files.
PARTS = [
    # license/README.md of Kotlin lists what the standard library contains.
    (r"org\.jetbrains\.kotlin:kotlin-stdlib$", "Google Web Toolkit", [KOTLIN + "third_party/gwt_license.txt"]),
    (r"org\.jetbrains\.kotlin:kotlin-stdlib$", "Guava", [KOTLIN + "third_party/guava_license.txt"]),
    (r"org\.jetbrains\.kotlin:kotlin-stdlib$", "ThreeTen-Backport", [KOTLIN + "third_party/threetenbp_license.txt"]),
    (r"org\.jetbrains\.kotlin:kotlin-stdlib$", "Boost", [KOTLIN + "third_party/boost_LICENSE.txt"]),
    # Its native library has libffi in it.
    (r"net\.java\.dev\.jna:jna$", "libffi", ["java-native-access/jna/{v}/native/libffi/LICENSE"]),
    # Its README: a line-by-line port of this C++ library, at this commit.
    (r"zmij$", "zmij (C++)", ["vitaut/zmij/b35b64a2ba63da9ea7c0a72fd2651e89743966c9/LICENSE"]),
    # A copy of the list is in the app. The file of the list did not change since 2016.
    (r"com\.squareup\.okhttp3:okhttp-android$", "Public Suffix List", [
        "square/okhttp/parent-{v}/okhttp/src/jvmTest/resources/okhttp3/internal/publicsuffix/NOTICE",
        "publicsuffix/list/815dac29e09cf76936fe5e3a94ad835ac008b942/LICENSE",
    ]),
]

# In the app without being a dependency that Gradle or Cargo lists: name, license, files. `{v}` is the Rust toolchain.
RUST = "rust-lang/rust/{v}/"
EXTRA = [
    # The file did not change since 2016, and the icons have no versions.
    ("Material Symbols", "Apache License 2.0", [
        "google/material-design-icons/68e015dbbb6b730b5fe4934e8507cd5a465c8a3d/LICENSE",
    ]),
    ("Rust standard library", "Apache License 2.0", [
        RUST + "COPYRIGHT",
        RUST + "LICENSE-APACHE",
        RUST + "library/compiler-builtins/LICENSE.txt",
        RUST + "library/compiler-builtins/libm/LICENSE.txt",
    ]),
]

# No file anywhere in its project, but Google ships its notice with its own libraries: the name it has there.
IN_GOOGLE_NOTICES = {"com.google.code.findbugs:jsr305": "JSR 305", "javax.inject:javax.inject": "JSR 330"}


# The license of these asks for a copyright notice, but their authors wrote none, in the crate or in the repository at its
# tag. They show the license as it is. LicenseTest has the same list.
WITHOUT_COPYRIGHT = {"cargo_metadata", "winnow", "zmij"}


def address(path, version):
    url = path if path.startswith("https://") else GITHUB + path
    return url.replace("{v}", version)


def files_of(library, version):
    for pattern, paths in LIBRARIES:
        if re.match(pattern, library):
            return [address(path, version) for path in paths]
    return []


def parts_of(library, version):
    return [
        (name, [address(path, version) for path in paths]) for pattern, name, paths in PARTS if re.match(pattern, library)
    ]
