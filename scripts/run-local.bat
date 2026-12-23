@echo off
setlocal EnableExtensions EnableDelayedExpansion
rem Load local.env and start the Spring Boot backend with the 'local' profile.
cd /d "%~dp0.."

if not exist "local.env" (
  echo local.env not found. Run scripts\init.bat first.
  exit /b 1
)

for /f "usebackq eol=# tokens=1,* delims==" %%A in ("local.env") do (
  set "_K=%%A"
  set "_V=%%B"
  if defined _V set "!_K!=!_V!"
)

if not defined DB_PASSWORD (
  echo ERROR: set DB_PASSWORD in local.env (your local MySQL root password^).
  exit /b 1
)

mvn spring-boot:run -Dspring-boot.run.profiles=local %*
