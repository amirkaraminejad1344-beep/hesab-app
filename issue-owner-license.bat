@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo ================================================
echo   صدور مجوز دائمی مالک - حسابداری خانواده
echo ================================================
echo.
set /p PHONE=شماره موبایل مالک را وارد کنید (09xxxxxxxxx):
if "%PHONE%"=="" goto missing
node tools\license\issue-license.cjs owner "%PHONE%"
echo.
echo فایل JSON و کد متنی در پوشه tools\license ساخته می‌شوند.
goto end
:missing
echo شماره موبایل وارد نشده است.
:end
pause
