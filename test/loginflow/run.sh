#!/bin/bash
# 登录流程回归：起一个仿真 wenku8 登录服务，用项目里真实的 Net/Wenku 代码跑一遍。
set -e
cd "$(dirname "$0")"
PORT=${PORT:-8801}
JAVAC=${JAVAC:-javac}
JAVA=${JAVA:-java}
rm -rf out && mkdir -p out
"$JAVAC" -nowarn -encoding UTF-8 -d out src/*.java shim/com/yg/lightread/*.java drv/Drv.java
PORT=$PORT STALE=1 python3 mock_wenku8.py > mock.out 2>&1 &
MOCK=$!
trap 'kill $MOCK 2>/dev/null || true' EXIT
sleep 1.5
for sc in ok badcode badpass reload3; do
  echo "########## $sc"
  : > server.log
  "$JAVA" -Dfile.encoding=UTF-8 -Dcode.file=code.txt -cp out Drv "http://127.0.0.1:$PORT" "$sc"
  echo "--- 服务端日志 ---"; cat server.log
done
