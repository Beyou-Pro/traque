#!/bin/sh
# Takes pictures in the game, without a screen (needs Xvfb). Usage: tools/hub/photos.sh plan.json
#
# {"out": "/tmp/shots", "seed": 42,                                      no seed: flat world, whose grass is at y = -61
#  "structures": [{"file": "/tmp/a.nbt", "at": [0, -61, 0]}],            absolute paths, corner with the lowest x, y, z
#  "commands": ["time set 13000"], "wait": 60, "gui": false, "spectator": true,
#  "shots": [{"name": "a", "x": 0, "y": -50, "z": 0, "yaw": 0, "pitch": 20, "fov": 70, "wait": 60, "commands": []}]}
#
# A shot may also have "use": true, one right click on what is in the middle of the view (not as a spectator), then "click": [x, y], a left click
# in the screen that opened, from its middle. "wait" starts after them. The next shot closes the screen. "hold": true keeps the right button down
# until the next shot, to look through the binoculars. "hover": [x, y] puts the mouse there, like "click".
#
# With "hub": true, a shot counts x, y, z from the lowest corner of the hub of the world. Without x, the player stays where they are.
# EXTRA=-PphotosExample adds the example addon.
# yaw: 0 looks south (+z), 90 west, 180 north, -90 east. A positive pitch looks down. y is that of the eyes. "wait" is in ticks.
set -e
plan=$(realpath "$1")
cd "$(dirname "$0")/../.."
size=${SIZE:-1280x720}
mkdir -p run/photos
[ -f run/photos/options.txt ] || printf 'renderDistance:10\nsimulationDistance:5\nmaxFps:260\nonboardAccessibility:false\ntutorialStep:none\nsoundCategory_master:0.0\nguiScale:2\nskipMultiplayerWarning:true\njoinedFirstServer:true\n' > run/photos/options.txt
LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a -s "-screen 0 ${size}x24" ./gradlew runPhotos $EXTRA -Pphotos="$plan" -PphotosWidth="${size%x*}" -PphotosHeight="${size#*x}" > run/photos/log.txt 2>&1 || true
grep -E "PHOTOS|FAILED|error:|IllegalState|Unknown|No key" run/photos/log.txt | grep -v -E "UnknownHost|OpenAL" | head -40
grep -q "PHOTOS done" run/photos/log.txt
