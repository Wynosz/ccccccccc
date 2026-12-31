@echo off
for %%v in (1.21.1 1.21.4 1.21.5 1.21.6 1.21.11) do call gradle build -Pmc=%%v
pause
