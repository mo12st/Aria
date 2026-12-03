#!/bin/bash
set -x
mkdir -p shots
adb wait-for-device
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global window_animation_scale 0 || true
adb shell input keyevent 82 || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.aria.player android.permission.READ_MEDIA_AUDIO || true
adb shell pm grant com.aria.player android.permission.POST_NOTIFICATIONS || true
adb shell mkdir -p /sdcard/Music
for f in music/*.mp3; do
  adb push "$f" /sdcard/Music/
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Music/$(basename $f)" >/dev/null
done
adb shell content call --uri content://media/ --method scan_volume --arg external_primary || true
sleep 10
adb shell content query --uri content://media/external/audio/media --projection _display_name:is_music:duration > shots/mediastore.txt 2>&1 || true
cat shots/mediastore.txt
shot() { # name, extras...
  name=$1; shift
  adb shell am force-stop com.aria.player
  adb shell am start -n com.aria.player/.MainActivity --ez aria_demo true "$@"
  sleep 12
  adb exec-out screencap -p > shots/$name.png
}
shot 01_home --ei aria_tab 0 --ez aria_play true
sleep 3; adb exec-out screencap -p > shots/01_home.png
shot 02_library --ei aria_tab 2
shot 03_now_art --ez aria_play true --ez aria_now true --ez aria_lyrics false
shot 04_now_lyrics --ez aria_play true --ez aria_now true --ez aria_lyrics true
shot 05_liked --ez aria_open_dummy true --es aria_open liked
shot 06_playlist --es aria_open playlist
shot 07_settings --ei aria_tab 3
shot 08_search --ei aria_tab 1
adb logcat -d -s AndroidRuntime:E > shots/crash.txt || true
shot 09_home_light --ei aria_tab 0 --ei aria_theme 1
shot 10_library_light --ei aria_tab 2 --ei aria_theme 1
shot 11_playlist_light --es aria_open playlist --ei aria_theme 1
ls -la shots
