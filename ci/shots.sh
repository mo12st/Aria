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
for z in dancing-cat rainbow-trail; do
  adb shell mkdir -p /data/local/tmp/pk/$z
  for f in plugins/src/$z/*; do adb push "$f" /data/local/tmp/pk/$z/; done
  adb shell run-as com.aria.player mkdir -p files/plugins/$z
  adb shell "run-as com.aria.player sh -c 'cp /data/local/tmp/pk/$z/* files/plugins/$z/'"
done
adb shell run-as com.aria.player ls -R files/plugins > shots/plugins_ls.txt 2>&1 || true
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
# now playing overflow menu (Spotify bridge entries)
shot 23_now_menu --ez aria_play true --ez aria_now true --ez aria_lyrics false --ez aria_menu true
shot 28_np_poster --ez aria_play true --ez aria_now true --ez aria_lyrics false --ei aria_npstyle 1
shot 29_np_vinyl --ez aria_play true --ez aria_now true --ez aria_lyrics false --ei aria_npstyle 2
shot 30_np_cover --ez aria_play true --ez aria_now true --ez aria_lyrics false --ei aria_npstyle 3
shot 31_np_cover_menu --ez aria_play true --ez aria_now true --ez aria_lyrics false --ei aria_npstyle 3 --ez aria_menu true
shot 24_home_playing --ei aria_tab 0 --ez aria_play true
shot 25_playlist_playing --es aria_open playlist --ez aria_play true
shot 05_liked --ez aria_open_dummy true --es aria_open liked
shot 06_playlist --es aria_open playlist
shot 07_settings --ei aria_tab 3
shot 12_now_cat --ez aria_play true --ez aria_now true --ez aria_lyrics false --es aria_plugins dancing-cat,rainbow-trail
shot 13_settings2 --ei aria_tab 3 --ez aria_eq true --ez aria_ambient true --ez aria_spatial true --ei aria_preset 3
adb shell input swipe 540 1800 540 400 300; sleep 2; adb exec-out screencap -p > shots/13_settings2.png
adb shell input swipe 540 1800 540 400 300; sleep 2; adb exec-out screencap -p > shots/14_settings3.png
adb shell input swipe 540 1800 540 400 300; sleep 2; adb exec-out screencap -p > shots/15_settings4.png
for n in 17 18 19 20 21 22; do adb shell input swipe 540 1800 540 400 300; sleep 2; adb exec-out screencap -p > shots/${n}_settings.png; done
shot 08_search --ei aria_tab 1
adb logcat -d -s AndroidRuntime:E > shots/crash.txt || true
shot 09_home_light --ei aria_tab 0 --ei aria_theme 1
shot 10_library_light --ei aria_tab 2 --ei aria_theme 1
shot 11_playlist_light --es aria_open playlist --ei aria_theme 1
# queue persistence: play, kill the process, relaunch normally (no demo extras)
shot 16_restore_play --ei aria_tab 0 --ez aria_play true
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell am force-stop com.aria.player
adb shell am start -n com.aria.player/.MainActivity
sleep 14; adb exec-out screencap -p > shots/16_restore_after_kill.png
for l in ink paper midnight rose mocha mint sunset; do
  shot look_$l --ei aria_tab 0 --ez aria_play true --es aria_look $l
done
shot look_ink_now --ez aria_play true --ez aria_now true --es aria_look ink
shot look_paper_now --ez aria_play true --ez aria_now true --es aria_look paper
shot ar_home --es aria_lang ar --ei aria_tab 0 --ez aria_play true
shot ar_now_lyrics --es aria_lang ar --ez aria_play true --ez aria_now true --ez aria_lyrics true
shot ar_settings --es aria_lang ar --ei aria_tab 3
shot ar_library --es aria_lang ar --ei aria_tab 2
shot eg_home --es aria_lang ar-EG --ei aria_tab 0 --ez aria_play true
shot 26_theme_home --ei aria_tab 0 --ez aria_play true --ez aria_themeplugin true
shot 27_theme_now --ez aria_play true --ez aria_now true --ez aria_lyrics false --ez aria_themeplugin true
# audio latency diagnostics (ANC experiment)
adb shell am force-stop com.aria.player
adb shell am start -n com.aria.player/.MainActivity --ez aria_demo true --ez aria_diag true
sleep 10
adb logcat -d -s AriaDiag > shots/diag.txt 2>&1 || true
ls -la shots
