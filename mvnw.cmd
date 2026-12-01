<# : batch portion
@REM ----------------------------------------------------------------------------
@REM Licensed to the Apache Software Foundation (ASF) under one
@REM or more contributor license agreements.  See the NOTICE file
@REM distributed with this work for additional information
@REM regarding copyright ownership.  The ASF licenses this file
@REM to you under the Apache License, Version 2.0 (the
@REM "License"); you may not use this file except in compliance
@REM with the License.  You may obtain a copy of the License at
@REM
@REM    http://www.apache.org/licenses/LICENSE-2.0
@REM
@REM Unless required by applicable law or agreed to in writing,
@REM software distributed under the License is distributed on an
@REM "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
@REM KIND, either express or implied.  See the License for the
@REM specific language governing permissions and limitations
@REM under the License.
@REM ----------------------------------------------------------------------------

@REM ----------------------------------------------------------------------------
@REM Apache Maven Wrapper startup batch script, version 3.3.2
@REM ----------------------------------------------------------------------------

@echo off
setlocal

set "WRAPPER_DIR=%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$wrapperUrl = (Get-Content -Path '%WRAPPER_DIR%.mvn\wrapper\maven-wrapper.properties' | Where-Object { $_ -match '^distributionUrl=' }) -replace '^distributionUrl=', ''; $zipName = Split-Path $wrapperUrl -Leaf; $mainName = $zipName -replace '-bin\.zip$', ''; $m2 = if ($env:MAVEN_USER_HOME) { $env:MAVEN_USER_HOME } else { Join-Path $HOME '.m2' }; $dest = Join-Path $m2 ('wrapper\dists\' + $mainName + '-bin\default'); if (-not (Test-Path (Join-Path $dest 'bin\mvn.cmd'))) { New-Item -ItemType Directory -Force -Path $dest | Out-Null; $tmp = Join-Path ([System.IO.Path]::GetTempPath()) $zipName; Invoke-WebRequest -Uri $wrapperUrl -OutFile $tmp; Expand-Archive -Path $tmp -DestinationPath $dest -Force; Get-ChildItem (Join-Path $dest $mainName) | Move-Item -Destination $dest -Force; Remove-Item (Join-Path $dest $mainName) -Force; Remove-Item $tmp -Force }; & (Join-Path $dest 'bin\mvn.cmd') @args" %*
exit /b %ERRORLEVEL%
#>
