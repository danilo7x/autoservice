@echo off
rem Roda as 91 verificacoes automaticas das regras de negocio (base temporaria; nao mexe nos seus dados).
chcp 65001 >nul
cd /d "%~dp0"
if exist out-teste rmdir /s /q out-teste
javac -encoding UTF-8 -d out-teste -sourcepath src\main\java;src\test\java src\test\java\br\ufrn\imd\autoservice\VerificacaoRegras.java
if errorlevel 1 (
    echo Falha na compilacao. Verifique se o JDK 17+ esta instalado: javac -version
    pause
    exit /b 1
)
java -Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -cp out-teste br.ufrn.imd.autoservice.VerificacaoRegras
pause
