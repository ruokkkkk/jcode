@echo off
setlocal

:: Check if application.properties exists and contains an API key
if exist "src\main\resources\application.properties" (
    findstr /C:"openai.api.key=" src\main\resources\application.properties >nul
    if errorlevel 1 (
        echo ERROR: openai.api.key not found in application.properties
        echo Please configure your OpenAI API key in src\main\resources\application.properties
        exit /b 1
    )
) else (
    if "%OPENAI_API_KEY%"=="" (
        echo ERROR: OPENAI_API_KEY environment variable is not set.
        echo Please set your OpenAI API key:
        echo   set OPENAI_API_KEY=your-key-here
        exit /b 1
    )
)

:: Ensure sh.exe is in PATH for AgentScope shell command execution on Windows
where sh.exe >nul 2>&1
if errorlevel 1 (
    where git.exe >nul 2>&1
    if not errorlevel 1 (
        for /f "delims=" %%i in ('where git.exe') do set "GIT_CMD_DIR=%%~dpi"
    )
)

if defined GIT_CMD_DIR (
    pushd "%GIT_CMD_DIR%" 2>nul
    if not errorlevel 1 (
        cd ..
        set "GIT_ROOT=%CD%"
        popd
        if exist "%GIT_ROOT%\bin\sh.exe" (
            set "PATH=%GIT_ROOT%\bin;%PATH%"
        ) else if exist "%GIT_ROOT%\usr\bin\sh.exe" (
            set "PATH=%GIT_ROOT%\usr\bin;%PATH%"
        )
    )
)

:: Prevent MSYS/Git Bash from auto-converting Windows paths
set "MSYS_NO_PATHCONV=1"

call mvnw.cmd exec:java -q
