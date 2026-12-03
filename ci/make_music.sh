#!/bin/bash
# Generates 8 tiny test tracks with tags and cover art (sine tones, no copyrighted audio).
set -e
mkdir -p music
i=0
while IFS='|' read -r title artist album color freq; do
  i=$((i+1))
  ffmpeg -y -loglevel error -f lavfi -i "sine=frequency=${freq}:duration=90" \
    -f lavfi -i "gradients=s=500x500:c0=${color}:c1=0x101018:duration=1:speed=0.0001" -frames:v 1 \
    -map 0:a -map 1:v -c:a libmp3lame -b:a 96k -c:v mjpeg -id3v2_version 3 \
    -metadata title="$title" -metadata artist="$artist" -metadata album="$album" -metadata track="$i" \
    -disposition:v attached_pic "music/$i.mp3" || \
  ffmpeg -y -loglevel error -f lavfi -i "sine=frequency=${freq}:duration=90" \
    -f lavfi -i "color=c=${color}:s=500x500:d=1" -frames:v 1 \
    -map 0:a -map 1:v -c:a libmp3lame -b:a 96k -c:v mjpeg -id3v2_version 3 \
    -metadata title="$title" -metadata artist="$artist" -metadata album="$album" -metadata track="$i" \
    -disposition:v attached_pic "music/$i.mp3"
done <<'LIST'
Midnight Drive|Nova Lane|Neon Hours|0x8E2DE2|220
Golden Hour|Nova Lane|Neon Hours|0xF5C518|262
Paper Boats|The Quiet Sea|Low Tide|0x11998E|294
Salt and Light|The Quiet Sea|Low Tide|0x2193B0|330
Cairo Nights|Layla Rahman|Sahar|0xEC407A|349
Echo Valley|Layla Rahman|Sahar|0xFF512F|392
Static Bloom|Kite Runner|Glasswork|0x5B1FD0|440
Afterglow|Kite Runner|Glasswork|0xFF7043|494
LIST
ls -la music
