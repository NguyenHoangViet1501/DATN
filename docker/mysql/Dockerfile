# syntax=docker/dockerfile:1
#
# MySQL 8.0.41 — khớp đúng server version của dump (doc/accounting_data.sql:
# "MySQL dump 10.13 Distrib 8.0.41, Server version 8.0.41") để không gặp khác biệt
# cú pháp/collation giữa các minor version.
#
# Vì sao COPY my.cnf mà không bind mount: MySQL BỎ QUA config file nếu file đó world-writable,
# và bind mount từ Windows (Docker Desktop) luôn hiện quyền 0777 → config bị lờ đi không báo
# lỗi rõ ràng. COPY vào image thì quyền do image quyết định, chạy giống nhau trên Windows local
# và trên server Linux.
FROM mysql:8.0.41

COPY my.cnf /etc/mysql/conf.d/costmatch.cnf
RUN chmod 0644 /etc/mysql/conf.d/costmatch.cnf
