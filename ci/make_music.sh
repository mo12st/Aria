#!/bin/bash
# Generates 8 test tracks (sine tones, no copyrighted audio) with tags and cover art.
set -e
mkdir -p music tmp
i=0
while IFS='|' read -r title artist album color freq; do
  i=$((i+1))
  ffmpeg -y -loglevel error -f lavfi -i "color=c=${color}:s=500x500:d=1" \
    -vf "drawbox=x=90:y=90:w=320:h=320:color=white@0.18:t=fill,drawbox=x=190:y=190:w=120:h=120:color=black@0.35:t=fill" -frames:v 1 tmp/$i.jpg
  ffmpeg -y -loglevel error -f lavfi -i "sine=frequency=${freq}:duration=90" -c:a libmp3lame -b:a 64k tmp/$i.mp3
  ffmpeg -y -loglevel error -i tmp/$i.mp3 -i tmp/$i.jpg -map 0:a -map 1:v -c copy -id3v2_version 3 \
    -metadata title="$title" -metadata artist="$artist" -metadata album="$album" -metadata track="$i" \
    -disposition:v attached_pic music/$i.mp3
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
