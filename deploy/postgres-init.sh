#!/bin/sh
# Runs once, when the database volume is first created. One user and one schema per service (D-12).
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<SQL
create role promise_core login password '${PROMISE_CORE_DB_PASSWORD}';
create role promise_insights login password '${PROMISE_INSIGHTS_DB_PASSWORD}';
create database promise;
revoke all on database promise from public;
grant connect on database promise to promise_core, promise_insights;
SQL
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname promise <<SQL
create schema core authorization promise_core;
create schema insights authorization promise_insights;
SQL
