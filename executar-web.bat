@echo off
rem Compila e abre a interface web do AutoService em http://localhost:8080. Requer JDK 17 ou superior.
rem Opcoes: --porta=8080  --dados=dados  --sem-navegador
chcp 65001 >nul
cd /d "%~dp0"
if exist out rmdir /s /q out
javac -encoding UTF-8 -d out -sourcepath src\main\java src\main\java\br\ufrn\imd\autoservice\AppWeb.java
if errorlevel 1 (
    echo Falha na compilacao. Verifique se o JDK 17+ esta instalado: javac -version
    pause
    exit /b 1
)
xcopy /e /i /q /y src\main\resources out >nul
java -Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -cp out br.ufrn.imd.autoservice.AppWeb %*
pause
