@echo off
call "%~dp0..\module.bat" RichMobFarming runClient %*
exit /b %ERRORLEVEL%
