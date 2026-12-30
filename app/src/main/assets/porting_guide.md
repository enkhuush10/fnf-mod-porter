# Psych Engine -> V-Slice 0.8.x porting guide

Researched 2026-12-31. Latest stable Funkin' release seen: v0.8.7.
[V] = checked against official docs or source. [M] = from model memory, verify before trusting.

## Rules for the AI porter
- Output one Haxe-style .hxc scripted class per file. Never output Lua.
- Import every class you use. Class names must be unique across all mods. [V]
- Default imports: funkin.Assets, funkin.Paths, funkin.Preferences, funkin.util.Constants, flixel.FlxG. [V]
- Do not use abstracts or abstract enums. Use their underlying values. [V]
- Blocked: Sys, sys.*, haxe.Http, haxe.Unserializer, cpp.Lib, openfl.Lib, lime.system.*, polymod.*, hscript.*, funkin.util.macro.*, FlxG.save. [V]
- Reflect and Type are replaced by funkin.util.ReflectUtil, so only some functions work. [V]
- If you are unsure an API exists, write // TODO with the original line. Do not guess.

## Metadata [V]
_polymod_meta.json: title, description, contributors, api_version "0.8.0", mod_version, license.
The game accepts >=0.8.0 <0.9.0.

## Folders
- scripts/ for .hxc [V]
- data/stages/, data/characters/ [V]
- shared/images/ for stage art [V]
- data/songs/<id>/<id>-metadata.json and -chart.json, songs/<id>/Inst.ogg, data/levels/, images/icons/ [M]

## Script classes
| Purpose | Extend | Constructor |
|---|---|---|
| Global | funkin.modding.module.Module | super(id, priority) [V] |
| Song | funkin.play.song.Song | super(songId) [V] |
| Note type | funkin.play.notes.notekind.NoteKind | super(kind, description) [V] |
| Event | funkin.play.event.SongEvent | super(eventId) [V] |
| Stage | funkin.play.stage.Stage | super(stageId) [M] |
| Character | funkin.play.character.SparrowCharacter | super(charId) [M] |

## Callbacks (import from funkin.modding.events.ScriptEvent) [V]
Use `override function name(event:Type) { super.name(event); ... }`
- ScriptEvent: onCreate, onDestroy, onSongStart, onSongEnd, onGameOver, onResume
- UpdateScriptEvent (.elapsed): onUpdate
- SongTimeScriptEvent (.beat, .step): onBeatHit, onStepHit
- HitNoteScriptEvent (.note, .judgement, .score, .healthChange, .comboCount): onNoteHit
- NoteScriptEvent (.note, .healthChange): onNoteIncoming, onNoteMiss
- CountdownScriptEvent (.step): onCountdownStart, onCountdownStep, onCountdownEnd
- SongLoadScriptEvent (.id, .difficulty, .notes, .events): onSongLoaded
- SongEventScriptEvent (.eventData): onSongEvent
- SongRetryEvent: onSongRetry. PauseScriptEvent: onPause
- event.cancel() works on cancelable events.
NoteKind only receives: onCreate, onDestroy, onUpdate, onNoteIncoming, onNoteHit, onNoteMiss, onNoteHoldDrop. No beat or step callbacks. [V]
Note hits fire for both strumlines. [V]
NoteKind matches notes by event.note.noteData.kind. [V]
SongEvent: override handleEvent(data:SongEventData), import funkin.data.song.SongData.SongEventData. [V]
Stage props: PlayState.instance.currentStage.getNamedProp(name) [V]

## Example [V signatures]
```haxe
import funkin.play.notes.notekind.NoteKind;
import funkin.modding.events.ScriptEvent.HitNoteScriptEvent;

class MyModHurtNote extends NoteKind {
  public function new() { super('Hurt Note', 'Damages on hit'); }
  override function onNoteHit(event:HitNoteScriptEvent) {
    event.healthChange = -0.3; // max health is 2.0
  }
}
```

## Psych Lua mapping [M]
| Psych | V-Slice |
|---|---|
| onCreate / onCreatePost | onCreate (stage objects may not exist yet; use onCountdownStart) |
| onUpdate(elapsed) | onUpdate, event.elapsed |
| onBeatHit / curBeat | onBeatHit, event.beat |
| onStepHit / curStep | onStepHit, event.step |
| goodNoteHit / opponentNoteHit | onNoteHit, check which strumline owns the note |
| noteMiss | onNoteMiss |
| onEvent(name, v1, v2) | one SongEvent class per event name |
| makeLuaSprite + addLuaSprite | new FunkinSprite, then add, or a stage JSON prop |
| doTweenX/Y/Alpha | FlxTween.tween |
| runTimer / onTimerCompleted | new FlxTimer().start |
| getRandomInt | FlxG.random.int |
| playSound | FunkinSound.playOnce(Paths.sound(name)) |

## Psych versions
- 0.6.3 and 0.7.3 use the older chart format: note lanes are relative to mustHitSection. [M]
- 1.0.x uses format "psych_v1": lanes 0-3 player, 4-7 opponent. [V, Song.hx]
- Legacy lane conversion: player = (lane < 4) == mustHitSection; newLane = lane % 4 + (player ? 0 : 4). [V]
- Old event notes have lane < 0: [time, -1, name, value1, value2]. [V]
- Week 7 and 0.1-0.3 charts store note types as numbers. [V]
- gfVersion may be stored as player3. [V]
- Script function names and class paths differ between 0.6.3, 0.7.x and 1.0. Check the original source before porting getPropertyFromClass calls. [M]

## Stage JSON [V]
version "1.0.1", name, cameraZoom, directory [M], props[], characters{bf,dad,gf: zIndex, position, scale, cameraOffsets}.
Prop: name, assetPath, position, scale[x,y], scroll[x,y] (default [0,0]), zIndex, alpha, isPixel, animType, animations, startingAnimation, danceEvery.
Psych Lua stages default to scroll factor 1, so set scroll [1,1] explicitly.

## Animations [V]
name, prefix, offsets, looped, flipX, flipY, frameRate, frameIndices.
Standard names: idle, danceLeft, danceRight, singLEFT/DOWN/UP/RIGHT, plus miss, -hold and -end suffixes.

## Known gaps in the converter
1. Old event notes and player3 are not handled; numeric note types are not mapped.
2. Stage props are not converted from Lua.
3. The app does not yet send this guide to Gemini.

## Sources
- github.com/FunkinCrew/funkin-modding-docs
- github.com/FunkinCrew/Funkin (tag v0.8.7; Module.hx read from main)
- github.com/ShadowMario/FNF-PsychEngine (source/backend/Song.hx)
