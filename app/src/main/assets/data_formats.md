# Data formats, file types and folder mapping

Researched 2026-12-31. [V] = read in official docs or source (Psych main branch, V-Slice docs and v0.8.7). [M] = memory, verify.

## Folder map
| Psych | V-Slice |
|---|---|
| data/<song>/<song>[-diff].json | data/songs/<id>/<id>-chart.json and -metadata.json [M] |
| songs/<song>/Inst.ogg, Voices[-postfix].ogg [V] | songs/<id>/Inst.ogg, Voices-<charId>.ogg [M] |
| characters/*.json | data/characters/*.json [V] |
| stages/*.json [V] | data/stages/*.json [V] |
| weeks/*.json [V] | data/levels/*.json [M] |
| images/ | shared/images/ for stage art [V] |
| *.lua, *.hx | scripts/*.hxc [V] |

## Psych song id rule [V]
Replace [~&;:<>#] and whitespace with '-', remove [.,'"%?!], trim, lowercase.

## File types [V]
- Audio .ogg, video .mp4
- Sparrow atlas: png + xml
- Packer atlas: png + txt
- Aseprite/TexturePacker: png + json (V-Slice character render types do not list this, so it needs converting to Sparrow XML)
- Animate atlas: folder with Animation.json and spritemapN.json/png
- Multi-atlas: comma-separated image names, maps to V-Slice multisparrow
- Shaders: .frag, .vert

## Psych stage JSON [V]
directory, defaultZoom, isPixelStage, stageUI, boyfriend[x,y], girlfriend[x,y], opponent[x,y], hide_girlfriend, camera_boyfriend, camera_opponent, camera_girlfriend, camera_speed, preload, objects[].
objects[]: type (sprite, animatedSprite, square, gf, dad, boyfriend and their Group forms), name, image, x, y, scale[x,y], scroll[x,y], color, alpha, angle, antialiasing, flipX, flipY, filters, animations[{anim,name,fps,loop,indices,offsets}], firstAnimation.
Default positions: bf [770,100], gf [400,130], dad [100,100]. Default zoom 0.9.

Conversion, so stages with objects[] can be ported by code:
- sprite -> prop {name, assetPath:image, position:[x,y], scale, scroll, alpha, flipX}
- animatedSprite -> same plus animType and animations (anim->name, name->prefix, fps->frameRate, loop->looped, indices->frameIndices)
- square -> assetPath is the hex color
- array order -> zIndex (10, 20, 30...), with characters placed where their marker appears
- antialiasing false -> isPixel true

## Psych week JSON [V]
songs[[name, icon, [r,g,b]]], weekCharacters, weekBackground, weekBefore, storyName, weekName, startUnlocked, hiddenUntilUnlocked, hideStoryMode, hideFreeplay, difficulties (string). Order may come from weeks/weekList.txt.

## V-Slice level JSON [V]
version, name, capsule{name,offsets}, titleAsset, props[{assetPath,scale,alpha,isPixel,danceEvery,offsets,animations,startingAnimation,flipX,flipY}], visible, songs[ids], background ("#F9CF51").

## V-Slice character JSON [V]
version "1.0.0", name, renderType (sparrow, packer, animateatlas, multisparrow), assetPath, scale, healthIcon{id,scale,flipX,isPixel,offsets}, death{cameraOffsets,cameraZoom,preTransitionDelay}, offsets, cameraOffsets, isPixel, danceEvery (1), flipX, startingAnimation (idle), singTime (steps, default 8), animations[].
multisparrow: extra sheets go in each animation's assetPath.

## Psych character JSON [M]
animations[{anim,name,fps,loop,indices,offsets}], image, scale, sing_duration, healthicon, position, camera_position, flip_x, no_antialiasing, healthbar_colors, vocals_file.

## Converter fixes to make
1. Convert stage objects[] as above.
2. Use the Psych song id rule.
3. Map comma-separated images to multisparrow.
4. Handle weekList.txt order and vocals_file.
