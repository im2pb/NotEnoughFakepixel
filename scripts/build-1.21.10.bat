@echo off
setlocal

rem Use the installed JDK 21 when JAVA_HOME is unset. Gradle falls back to PATH.
if not defined JAVA_HOME (
    for /d %%J in ("%ProgramFiles%\Java\jdk-21" "%ProgramFiles%\Java\jdk-21.*") do (
        if not defined JAVA_HOME if exist "%%~fJ\bin\javac.exe" set "JAVA_HOME=%%~fJ"
    )
)

pushd "%~dp0..\1.21.10" || exit /b 1
call ".\gradlew.bat" :assemble %*
set "NEF_BUILD_STATUS=%ERRORLEVEL%"
if "%NEF_BUILD_STATUS%"=="0" echo Build output: "%CD%\build\libs"
popd
exit /b %NEF_BUILD_STATUS%
