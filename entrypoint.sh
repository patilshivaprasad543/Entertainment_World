#!/bin/sh
set -e

if [ -z "${SPRING_DATASOURCE_URL:-}" ] && [ -n "${DATABASE_URL:-}" ]; then
  proto_stripped="${DATABASE_URL#*://}"
  creds="${proto_stripped%%@*}"
  host_and_db="${proto_stripped#*@}"
  export SPRING_DATASOURCE_USERNAME="${creds%%:*}"
  export SPRING_DATASOURCE_PASSWORD="${creds#*:}"
  host_port="${host_and_db%%/*}"
  db_name="${host_and_db#*/}"
  case "$host_port" in
    *:*) ;;
    *) host_port="${host_port}:5432" ;;
  esac
  export SPRING_DATASOURCE_URL="jdbc:postgresql://${host_port}/${db_name}"
fi

exec java ${JAVA_OPTS:--XX:MaxRAMPercentage=70.0 -XX:+UseSerialGC} -Dserver.port=${PORT:-8008} -jar /app/app.war
