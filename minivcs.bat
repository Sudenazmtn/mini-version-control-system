@echo off
rem Runs minivcs in the current folder, e.g.:  C:\path\to\minivcs.bat status
java -cp "%~dp0build\classes" minivcs.cli.Main %*
