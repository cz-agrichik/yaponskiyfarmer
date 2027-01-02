@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"
set "R=core\src\main\resources"
set "K=core\src\main\kotlin\angr\yaponskiyfarmer\core\learn"
set "FIND=%SystemRoot%\System32\find.exe"

rem Только если новые файлы уже на месте
if not exist "%R%\ru\lessons.txt" echo Не вижу новых файлов: скрипт должен лежать в папке проекта yaponskiyfarmer. Ничего не удалено.& pause & exit /b 1
if not exist "%R%\patterns\all.txt" echo Не вижу новых файлов: скрипт должен лежать в папке проекта yaponskiyfarmer. Ничего не удалено.& pause & exit /b 1
if not exist "%K%\Patterns.kt" echo Не вижу новых файлов: скрипт должен лежать в папке проекта yaponskiyfarmer. Ничего не удалено.& pause & exit /b 1

rem Удаляется только файл, в котором стоит пометка о переезде. Без пометки - остаётся
for %%F in (lessons\culture.txt lessons\grammar.txt lessons\hello.txt lessons\kanji.txt lessons\writing.txt phrases\all.txt plan\kana.txt plan\lessons.txt) do (
    "%FIND%" "resources/patterns" "%R%\%%F" >nul 2>nul
    if not errorlevel 1 del "%R%\%%F"
)
"%FIND%" "Patterns.kt" "%K%\Phrases.kt" >nul 2>nul
if not errorlevel 1 del "%K%\Phrases.kt"

rem Папка удаляется, только если она пустая
for %%D in (lessons phrases plan) do rd "%R%\%%D" 2>nul

echo.
set "LEFT="
for %%D in (lessons phrases plan) do if exist "%R%\%%D\" set "LEFT=1"
if exist "%K%\Phrases.kt" set "LEFT=1"
for %%D in (lessons phrases plan) do if exist "%R%\%%D\" echo Осталась папка %R%\%%D - в ней есть файлы без моей пометки.
if exist "%K%\Phrases.kt" echo Остался файл %K%\Phrases.kt - в нём нет моей пометки.
if not defined LEFT echo Готово: старых файлов больше нет. Этот скрипт тоже можно удалить.
echo.
pause
