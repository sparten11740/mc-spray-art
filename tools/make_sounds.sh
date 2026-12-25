#!/bin/bash
# Makes the mod's sounds from noise. They are checked in, as other versions of the tools encode them differently.
# Needs ffmpeg and oggenc (vorbis-tools).
set -euo pipefail
cd "$(dirname "$0")"
tools=$PWD
cd "../sprayart/src/main/resources/assets/sprayart/sounds"
# A spray can's hiss, two seconds that loop: the noise goes on for half a second more, which fades out over its start.
ffmpeg -v error -f lavfi -i "anoisesrc=d=2.5:c=white:r=32000:a=0.5:s=7" -filter_complex "
  [0]highpass=f=1700,highpass=f=1700,lowpass=f=9500,equalizer=f=5200:t=q:w=0.8:g=5,tremolo=f=11:d=0.12,asplit[a][b];
  [a]atrim=0:2,afade=t=in:d=0.5:curve=qsin[start];
  [b]atrim=2:2.5,asetpts=PTS-STARTPTS,afade=t=out:d=0.5:curve=qsin[end];
  [start][end]amix=inputs=2:duration=first:normalize=0,volume=0.45" -ac 1 -f wav - \
  | oggenc --quiet --quality 3 --serial 1 --discard-comments --output spray.ogg -
# The ball that rattles in a shaken can, the cap pushed down, and the washer's water.
for sound in rattle press water; do
  node "$tools/make_sounds.mjs" "$sound" \
    | oggenc --quiet --quality 3 --serial 1 --discard-comments --output "$sound.ogg" -
done
