#!/bin/sh
set -e

# In demo mode only, generate a throwaway signing key so none has to be committed or typed.
if [ "$DEMO_MODE" = "true" ] && [ -z "$JWT_SECRET" ]; then
  JWT_SECRET="$(head -c 32 /dev/urandom | base64)"
  export JWT_SECRET
fi

exec java -jar /app/app.jar
