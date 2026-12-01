#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
#    http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
# ----------------------------------------------------------------------------

# ----------------------------------------------------------------------------
# Apache Maven Wrapper startup batch script, version 3.3.2
# ----------------------------------------------------------------------------

set -euf
[ "${MVNW_VERBOSE-}" != true ] || set -x

# OS specific support.
native_path() { printf %s\\n "$1"; }
case "$(uname)" in
CYGWIN* | MINGW*)
  [ -z "${JAVA_HOME-}" ] || JAVA_HOME="$(cygpath --unix "$JAVA_HOME")"
  native_path() { cygpath --path --windows "$1"; }
  ;;
esac

# set JAVACMD and JAVACCMD
set_java_home() {
  # In POSIX shells, Perak's IFS manipulation is avoided here
  if [ -n "${JAVA_HOME-}" ]; then
    if [ -x "$JAVA_HOME/jre/sh/java" ]; then
      # IBM's JDK on AIX uses strange locations for the executables
      JAVACMD="$JAVA_HOME/jre/sh/java"
      JAVACCMD="$JAVA_HOME/jre/sh/javac"
    else
      JAVACMD="$JAVA_HOME/bin/java"
      JAVACCMD="$JAVA_HOME/bin/javac"

      if [ ! -x "$JAVACMD" ] || [ ! -x "$JAVACCMD" ]; then
        echo "The JAVA_HOME environment variable is not defined correctly, so mvnw cannot run." >&2
        echo "JAVA_HOME is set to \"$JAVA_HOME\", but \"\$JAVA_HOME/bin/java\" or \"\$JAVA_HOME/bin/javac\" does not exist." >&2
        return 1
      fi
    fi
  else
    JAVACMD="$(
      'set' +e
      'unset' -f command 2>/dev/null || :
      'command' -v java
    )" || :
    JAVACCMD="$(
      'set' +e
      'unset' -f command 2>/dev/null || :
      'command' -v javac
    )" || :

    if [ ! -x "${JAVACMD-}" ] || [ ! -x "${JAVACCMD-}" ]; then
      echo "The JAVA_HOME environment variable is not defined correctly, so mvnw cannot run." >&2
      echo "JAVA_HOME is not set, and 'java' or 'javac' could not be found in your PATH." >&2
      return 1
    fi
  fi
}

# hash string like Java String::hashCode
hash_string() {
  str="${1:-}" h=0
  while [ -n "$str" ]; do
    char="${str%"${str#?}"}"
    h=$(((h * 31 + $(LC_CTYPE=C printf %d "'$char")) % 4294967296))
    str="${str#?}"
  done
  printf %x\\n $h
}

verbose() { :; }
[ "${MVNW_VERBOSE-}" != true ] || verbose() { printf %s\\n "${1-}"; }

die() {
  printf %s\\n "$1" >&2
  exit 1
}

trim() {
  # Remove leading and trailing whitespace, carriage returns, and newlines
  printf "%s" "${1}" | tr -d '\r\n' | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//'
}

# parse distributionUrl and optional distributionSha256Sum, requires .mvn/wrapper/maven-wrapper.properties
script_dir="$(dirname "$0")"
script_name="$(basename "$0")"
while [ -h "$script_dir/$script_name" ]; do
  link_target="$(readlink "$script_dir/$script_name")"
  case "$link_target" in
  /*)
    script_dir="$(dirname "$link_target")"
    script_name="$(basename "$link_target")"
    ;;
  *)
    script_dir="$(cd "$script_dir" && dirname "$link_target")"
    script_name="$(basename "$link_target")"
    ;;
  esac
done
wrapper_property_file="$(cd "$script_dir" && pwd)/.mvn/wrapper/maven-wrapper.properties"

distributionUrl=""
distributionSha256Sum=""
if [ -f "$wrapper_property_file" ]; then
  while IFS="=" read -r key value || [ -n "$key" ]; do
    case "$key" in
    distributionUrl) distributionUrl=$(trim "$value") ;;
    distributionSha256Sum) distributionSha256Sum=$(trim "$value") ;;
    esac
  done <"$wrapper_property_file"
fi
[ -n "$distributionUrl" ] || die "cannot read distributionUrl property in $wrapper_property_file"

case "${distributionUrl##*/}" in
maven-mvnd-*bin.*)
  MVN_CMD=mvnd.sh _MVNW_REPO_PATTERN=/maven/mvnd/
  case "${PROCESSOR_ARCHITECTURE-}${PROCESSOR_ARCHITEW6432-}:$(uname -a)" in
  *AMD64:CYGWIN* | *AMD64:MINGW*) distributionPlatform=windows-amd64 ;;
  :Darwin*x86_64) distributionPlatform=darwin-amd64 ;;
  :Darwin*arm64) distributionPlatform=darwin-aarch64 ;;
  :Linux*x86_64*) distributionPlatform=linux-amd64 ;;
  *)
    echo "Cannot detect native platform for mvnd on $(uname -a), falling back to java version" >&2
    ;;
  esac
  if [ -n "${distributionPlatform-}" ]; then
    distributionUrl="${distributionUrl%-bin.*}-$distributionPlatform.zip"
  fi
  ;;
*) MVN_CMD=mvn _MVNW_REPO_PATTERN=/org/apache/maven/ ;;
esac

# apply MVNW_REPOURL and calculate MAVEN_HOME
[ -z "${MVNW_REPOURL-}" ] || distributionUrl="$MVNW_REPOURL$_MVNW_REPO_PATTERN${distributionUrl#*"$_MVNW_REPO_PATTERN"}"
distributionUrlName="${distributionUrl##*/}"
distributionUrlNameMain="${distributionUrlName%.*}"
distributionUrlNameMain="${distributionUrlNameMain%-bin}"
MAVEN_USER_HOME="${MAVEN_USER_HOME:-${HOME}/.m2}"
MAVEN_HOME="${MAVEN_USER_HOME}/wrapper/dists/${distributionUrlNameMain}-bin/$(hash_string "$distributionUrl")"

exec_maven() {
  unset MVNW_VERBOSE MVNW_USERNAME MVNW_PASSWORD MVNW_REPOURL || :
  exec "$MAVEN_HOME/bin/$MVN_CMD" "$@" || die "cannot exec $MAVEN_HOME/bin/$MVN_CMD"
}

if [ -d "$MAVEN_HOME" ]; then
  verbose "found existing MAVEN_HOME at $MAVEN_HOME"
  [ ! -x "$MAVEN_HOME/bin/$MVN_CMD" ] || exec_maven "$@"
fi

case "${distributionUrl-}" in
*?-bin.zip | *?maven-mvnd-?*-?*.zip) ;;
*) die "distributionUrl is not valid, must match *-bin.zip or maven-mvnd-*.zip, but found '${distributionUrl-}'" ;;
esac

# prepare tmp dir
if TMP_DOWNLOAD_DIR="$(mktemp -d)" && [ -d "$TMP_DOWNLOAD_DIR" ]; then
  clean() { rm -rf -- "$TMP_DOWNLOAD_DIR"; }
  trap clean HUP INT TERM EXIT
else
  die "cannot create temp dir"
fi

mkdir -p -- "${MAVEN_HOME%/*}"

# Download and Install Apache Maven
verbose "Couldn't find MAVEN_HOME, downloading and installing it ..."
verbose "Downloading from: $distributionUrl"
verbose "Downloading to: $TMP_DOWNLOAD_DIR/$distributionUrlName"

# select .zip or .tar.gz if needed
if ! command -v unzip >/dev/null 2>&1; then
  distributionUrl="${distributionUrl%.zip}.tar.gz"
  distributionUrlName="${distributionUrl##*/}"
fi

# triggered dir
__MVNW_QUIET_CURL=--silent __MVNW_QUIET_WGET=--quiet __MVNW_QUIET_TAR=''
[ "${MVNW_VERBOSE-}" != true ] || __MVNW_QUIET_CURL='' __MVNW_QUIET_WGET='' __MVNW_QUIET_TAR=v

case "${MVNW_PASSWORD:+has-password}" in
'') MVNW_USERNAME='' MVNW_PASSWORD='' ;;
has-password) [ -n "${MVNW_USERNAME-}" ] || MVNW_USERNAME='' ;;
esac

if [ -z "${MVNW_USERNAME-}" ] && command -v curl >/dev/null 2>&1; then
  curl ${__MVNW_QUIET_CURL:+"$__MVNW_QUIET_CURL"} -f -L -o "$TMP_DOWNLOAD_DIR/$distributionUrlName" "$distributionUrl" || die "cannot download $distributionUrl"
elif [ -n "${MVNW_USERNAME-}" ] && command -v curl >/dev/null 2>&1; then
  curl ${__MVNW_QUIET_CURL:+"$__MVNW_QUIET_CURL"} -f -L -u "$MVNW_USERNAME:$MVNW_PASSWORD" -o "$TMP_DOWNLOAD_DIR/$distributionUrlName" "$distributionUrl" || die "cannot download $distributionUrl"
elif [ -z "${MVNW_USERNAME-}" ] && command -v wget >/dev/null 2>&1; then
  wget ${__MVNW_QUIET_WGET:+"$__MVNW_QUIET_WGET"} -O "$TMP_DOWNLOAD_DIR/$distributionUrlName" "$distributionUrl" || die "cannot download $distributionUrl"
elif [ -n "${MVNW_USERNAME-}" ] && command -v wget >/dev/null 2>&1; then
  wget ${__MVNW_QUIET_WGET:+"$__MVNW_QUIET_WGET"} "--http-user=$MVNW_USERNAME" "--http-password=$MVNW_PASSWORD" -O "$TMP_DOWNLOAD_DIR/$distributionUrlName" "$distributionUrl" || die "cannot download $distributionUrl"
else
  die "cannot find curl or wget to download maven"
fi

if [ -n "${distributionSha256Sum-}" ]; then
  case "$distributionUrlName" in
  *.tar.gz) die "cannot verify checksum because .zip was replaced with .tar.gz" ;;
  esac
  if command -v sha256sum >/dev/null 2>&1; then
    echo "$distributionSha256Sum  $TMP_DOWNLOAD_DIR/$distributionUrlName" | sha256sum -c - >/dev/null 2>&1 || die "checksum validation failed"
  elif command -v shasum >/dev/null 2>&1; then
    echo "$distributionSha256Sum  $TMP_DOWNLOAD_DIR/$distributionUrlName" | shasum -a 256 -c - >/dev/null 2>&1 || die "checksum validation failed"
  else
    die "cannot find sha256sum or shasum to verify checksum"
  fi
fi

# unzip and move
if command -v unzip >/dev/null 2>&1; then
  unzip ${__MVNW_QUIET_CURL:+-q} "$TMP_DOWNLOAD_DIR/$distributionUrlName" -d "$TMP_DOWNLOAD_DIR" || die "cannot unzip $distributionUrlName"
else
  tar xzf${__MVNW_QUIET_TAR} "$TMP_DOWNLOAD_DIR/$distributionUrlName" -C "$TMP_DOWNLOAD_DIR" || die "cannot untar $distributionUrlName"
fi
printf %s\\n "$distributionUrl" >"$TMP_DOWNLOAD_DIR/$distributionUrlNameMain/.mvnw-url"
mv -- "$TMP_DOWNLOAD_DIR/$distributionUrlNameMain" "$MAVEN_HOME" || [ -d "$MAVEN_HOME" ] || die "cannot move $TMP_DOWNLOAD_DIR/$distributionUrlNameMain to $MAVEN_HOME"

clean || :
exec_maven "$@"
