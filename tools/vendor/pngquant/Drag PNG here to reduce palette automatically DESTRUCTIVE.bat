@echo off

set path=%~d0%~p0

:start

"%path%pngquant.exe" --verbose --ordered --speed=1 --quality=50-90 --ext=.png --force %1

shift
if NOT x%1==x goto start
