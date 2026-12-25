#!/bin/bash
# Cuts the mod's sounds from two recordings, both in the public domain (CC0 1.0). The sounds are checked in, as other
# versions of the tools encode them differently. Needs curl, ffmpeg and oggenc (vorbis-tools).
#   The can: "paint in spray.wav" by lukebadluck, https://freesound.org/s/339120/
#   The washer: "Pressure Washer" by richwise, https://freesound.org/s/580534/
set -euo pipefail
cd "$(dirname "$0")/../sprayart/src/main/resources/assets/sprayart/sounds"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
curl --fail --silent --show-error https://cdn.freesound.org/previews/339/339120_5246823-hq.mp3 --output "$work/can.mp3"
curl --fail --silent --show-error https://cdn.freesound.org/previews/580/580534_1481531-hq.mp3 --output "$work/washer.mp3"
limit="alimiter=limit=0.8:level=false"

save() {
  oggenc --quiet --quality 3 --serial 1 --discard-comments --output "$1.ogg" -
}

# once <name> <start> <seconds> <decibels> <fade out>: a part of the can's recording
once() {
  ffmpeg -v error -ss "$2" -t "$3" -i "$work/can.mp3" -map_metadata -1 -fflags +bitexact -ac 1 -ar 48000 -f wav \
    -af "highpass=f=60,volume=${4}dB,$limit,afade=t=in:d=0.004,areverse,afade=t=in:d=${5},areverse" - | save "$1"
}

# loop <name> <recording> <start> <decibels>: four seconds, over whose start what comes after them fades out
loop() {
  ffmpeg -v error -ss "$3" -t 4.6 -i "$work/$2.mp3" -map_metadata -1 -fflags +bitexact -ar 48000 -f wav \
    -filter_complex "[0]aformat=channel_layouts=mono,highpass=f=50,volume=${4}dB,$limit,asplit[a][b];
      [a]atrim=0:4,afade=t=in:d=0.6:curve=qsin[start];
      [b]atrim=4:4.6,asetpts=PTS-STARTPTS,afade=t=out:d=0.6:curve=qsin[end];
      [start][end]amix=inputs=2:duration=first:normalize=0" - | save "$1"
}

once rattle1 9.715 1.48 11 0.12
once rattle2 13.30 1.24 11 0.12
once rattle3 27.145 1.36 11 0.12
once rattle4 93.435 1.4 11 0.12
once press 72.63 0.45 27 0.33
loop spray can 64.2 27
loop water washer 31 13
