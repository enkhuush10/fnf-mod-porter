# Psych Lua functions (read from FunkinLua.hx, Psych main; older versions may differ)
These are PSYCH names. Translate them; never call them in V-Slice.
- Sprites: makeLuaSprite(tag,image,x,y), makeAnimatedLuaSprite, addLuaSprite(tag,inFront), removeLuaSprite, makeGraphic, scaleObject, setScrollFactor, setObjectCamera, setObjectOrder, screenCenter, setBlendMode
- Animation: addAnimationByPrefix(obj,name,prefix,fps,loop), addAnimationByIndices, playAnim, addOffset, characterDance
- Tweens/timers: startTween, doTweenX/Y/Angle/Alpha(tag,obj,value,seconds,ease), doTweenZoom, doTweenColor, noteTweenX/Y/Angle/Alpha/Direction, cancelTween, runTimer(tag,seconds,loops), cancelTimer. Callbacks: onTweenCompleted, onTimerCompleted
- Camera: cameraSetTarget, cameraShake(cam,intensity,seconds), cameraFlash, cameraFade, setCameraFollowPoint
- Game: getHealth/setHealth/addHealth (0 to 2), addScore, triggerEvent(name,v1,v2), startCountdown, endSong, getSongPosition, getCharacterX/Y, setCharacterX/Y
- Audio/video: playSound, stopSound, playMusic, soundFadeIn/Out, startVideo, startDialogue
- Globals: curBeat, curStep, curBpm, crochet, stepCrochet, downscroll, mustHitSection, screenWidth, screenHeight, songName, difficultyName, isStoryMode
