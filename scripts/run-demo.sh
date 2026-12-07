#!/usr/bin/env bash
# 运行毕业审核服务内置演示（5 个典型学生案例 + 中文报告）。
# 用法: scripts/run-demo.sh
set -euo pipefail
cd "$(dirname "$0")/.."

# 编译（mvn 自身会按 Homebrew/系统 JDK 发现 Java）
MVN="${MVN:-mvn}"
"$MVN" -q compile

# 选择可用的 java：优先 JAVA_HOME，其次 Homebrew OpenJDK，最后 PATH 上的 java
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA_BIN="$JAVA_HOME/bin/java"
elif [ -x /opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home/bin/java ]; then
  JAVA_BIN="/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home/bin/java"
else
  JAVA_BIN="java"
fi

exec "$JAVA_BIN" -Dfile.encoding=UTF-8 -cp target/classes com.school.audit.demo.AuditCli
