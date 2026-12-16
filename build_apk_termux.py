#!/usr/bin/env python3
"""
Build APK Nocta Satpam Lobby LANGSUNG di HP lewat Termux (tanpa GitHub Actions).

Cara pakai:
    1. Extract zip project ini di Termux (lihat README.md bagian Termux).
    2. Masuk ke folder project:  cd NoctaSatpamLobby
    3. Jalankan:  python build_apk_termux.py
    4. Tunggu (bisa 10-30 menit tergantung HP & internet, karena perlu
       download Android SDK ~500MB-1GB di langkah pertama kali jalan).
    5. Kalau sukses, APK ada di:
       app/build/outputs/apk/debug/app-debug.apk
       dan otomatis juga dicopy ke ~/storage/downloads/NoctaSatpamLobby.apk

Butuh storage kosong minimal ~3GB dan koneksi internet stabil.
"""

import os
import subprocess
import sys
import shutil

HOME = os.path.expanduser("~")
SDK_DIR = os.path.join(HOME, "android-sdk")
CMDLINE_TOOLS_ZIP_URL = "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
PROJECT_DIR = os.getcwd()


def run(cmd, **kwargs):
    print(f"\n$ {cmd}\n")
    result = subprocess.run(cmd, shell=True, **kwargs)
    if result.returncode != 0:
        print(f"\n❌ Perintah gagal (exit {result.returncode}): {cmd}")
        sys.exit(1)
    return result


def step(title):
    print("\n" + "=" * 60)
    print(f"  {title}")
    print("=" * 60)


def check_termux():
    if "com.termux" not in os.environ.get("PREFIX", ""):
        print("⚠️  Script ini didesain untuk Termux. Lanjut aja, tapi kalau")
        print("    ada perintah 'pkg' yang gagal, berarti kamu bukan di Termux.")


def install_packages():
    step("1/6 - Install paket dasar (Java, wget, unzip, dll)")
    run("pkg update -y")
    run("pkg upgrade -y")
    # openssl diinstall eksplisit & lebih dulu supaya versinya sinkron dengan
    # wget - kalau tidak, sering muncul error "libssl.so.X not found".
    run("pkg install -y openssl")
    run("pkg install -y openjdk-17 wget unzip git")


def setup_android_sdk():
    step("2/6 - Setup Android SDK command-line tools")
    if os.path.isdir(os.path.join(SDK_DIR, "cmdline-tools", "latest")):
        print("Android SDK sudah ada, skip download.")
        return

    os.makedirs(SDK_DIR, exist_ok=True)
    zip_path = os.path.join(SDK_DIR, "cmdline-tools.zip")
    run(f"wget -O {zip_path} '{CMDLINE_TOOLS_ZIP_URL}'")
    run(f"unzip -q -o {zip_path} -d {SDK_DIR}")

    # Google selalu kasih folder "cmdline-tools" polos; sdkmanager butuh
    # strukturnya di dalam folder bernama "latest".
    extracted = os.path.join(SDK_DIR, "cmdline-tools")
    latest = os.path.join(extracted, "latest")
    if not os.path.isdir(latest):
        tmp = os.path.join(SDK_DIR, "cmdline-tools-tmp")
        shutil.move(extracted, tmp)
        os.makedirs(extracted, exist_ok=True)
        shutil.move(tmp, latest)

    os.remove(zip_path)


def sdkmanager_bin():
    return os.path.join(SDK_DIR, "cmdline-tools", "latest", "bin", "sdkmanager")


def install_sdk_packages():
    step("3/6 - Install platform Android 34 + build-tools (terima lisensi otomatis)")
    sdkmanager = sdkmanager_bin()
    env = os.environ.copy()
    env["ANDROID_HOME"] = SDK_DIR
    env["ANDROID_SDK_ROOT"] = SDK_DIR

    run(f'yes | {sdkmanager} --licenses', env=env)
    run(
        f'{sdkmanager} "platform-tools" "platforms;android-34" "build-tools;34.0.0"',
        env=env,
    )


def install_gradle():
    step("4/6 - Install Gradle")
    check = subprocess.run("command -v gradle", shell=True, capture_output=True)
    if check.returncode == 0:
        print("Gradle sudah ada, skip.")
        return
    run("pkg install -y gradle")


def build_apk():
    step("5/6 - Build APK (gradle assembleDebug)")
    env = os.environ.copy()
    env["ANDROID_HOME"] = SDK_DIR
    env["ANDROID_SDK_ROOT"] = SDK_DIR

    local_props = os.path.join(PROJECT_DIR, "local.properties")
    with open(local_props, "w") as f:
        f.write(f"sdk.dir={SDK_DIR}\n")

    run("gradle assembleDebug --no-daemon --stacktrace", env=env, cwd=PROJECT_DIR)


def copy_result():
    step("6/6 - Copy hasil APK")
    apk_src = os.path.join(PROJECT_DIR, "app", "build", "outputs", "apk", "debug", "app-debug.apk")
    if not os.path.isfile(apk_src):
        print("❌ APK tidak ditemukan, build kemungkinan gagal di tengah jalan.")
        sys.exit(1)

    downloads = os.path.join(HOME, "storage", "downloads")
    if os.path.isdir(downloads):
        dst = os.path.join(downloads, "NoctaSatpamLobby.apk")
        shutil.copy(apk_src, dst)
        print(f"✅ APK berhasil dibuat & dicopy ke: {dst}")
    else:
        print(f"✅ APK berhasil dibuat di: {apk_src}")
        print("   (Folder ~/storage/downloads belum ada - jalankan 'termux-setup-storage'")
        print("    dulu kalau mau APK-nya otomatis masuk ke folder Download HP.)")


def main():
    check_termux()
    install_packages()
    setup_android_sdk()
    install_sdk_packages()
    install_gradle()
    build_apk()
    copy_result()


if __name__ == "__main__":
    main()
