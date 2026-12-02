#!/usr/bin/env sh
# Roda as 91 verificações automáticas das regras de negócio (base temporária; não mexe nos seus dados).
set -e
cd "$(dirname "$0")"
rm -rf out-teste
javac -encoding UTF-8 -d out-teste -sourcepath src/main/java:src/test/java src/test/java/br/ufrn/imd/autoservice/VerificacaoRegras.java
java -Dstdout.encoding=UTF-8 -cp out-teste br.ufrn.imd.autoservice.VerificacaoRegras
