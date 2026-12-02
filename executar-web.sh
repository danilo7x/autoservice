#!/usr/bin/env sh
# Compila e abre a interface web do AutoService em http://localhost:8080. Requer JDK 17 ou superior.
# Opções: --porta=8080  --dados=dados  --sem-navegador
set -e
cd "$(dirname "$0")"
rm -rf out
javac -encoding UTF-8 -d out -sourcepath src/main/java src/main/java/br/ufrn/imd/autoservice/AppWeb.java
cp -R src/main/resources/. out/
java -Dstdout.encoding=UTF-8 -cp out br.ufrn.imd.autoservice.AppWeb "$@"
