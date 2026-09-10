#!/usr/bin/env bash
#
# CostMatch — script điều khiển stack Docker (MySQL + BE + FE).
# Dùng chung cho local (Git Bash / WSL trên Windows) và server Linux.
#
# .gitlab-ci.yml gọi đúng `./deploy.sh rebuild` sau khi git pull → ĐỔI TÊN LỆNH NÀY LÀ VỠ CI.
#
# Chạy `./deploy.sh help` để xem danh sách lệnh.

set -euo pipefail

cd "$(dirname "$0")"

DUMP_DEFAULT="doc/accounting_data.sql"

# ---------- tiện ích in ----------
say() { printf '\033[1;36m==>\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[!]\033[0m %s\n' "$*" >&2; }
die() {
  printf '\033[1;31m[x]\033[0m %s\n' "$*" >&2
  exit 1
}

dc() { docker compose "$@"; }

require_env() {
  [ -f .env ] || die "Thiếu file .env. Chạy: cp .env.docker.example .env  rồi sửa mật khẩu."
}

# Đọc 1 biến từ .env (không source cả file để tránh chạy lệnh lạ nếu file bị sửa tay).
env_val() {
  local key="$1"
  sed -n "s/^[[:space:]]*${key}=//p" .env | tail -n1 | tr -d '\r'
}

confirm() {
  local prompt="$1" answer
  printf '%s [y/N] ' "$prompt"
  read -r answer
  case "$answer" in
  y | Y | yes | YES) return 0 ;;
  *) return 1 ;;
  esac
}

# ---------- lệnh ----------

cmd_up() {
  require_env
  say "Build image còn thiếu và khởi động stack"
  dc up -d --build
  cmd_ps
  print_urls
}

# Lệnh CI dùng: build lại từ đầu theo code mới nhất rồi thay container.
cmd_rebuild() {
  require_env
  say "Build lại image (pull base image mới nhất)"
  dc build --pull
  say "Thay container bằng image mới"
  dc up -d --remove-orphans
  say "Dọn image cũ không còn tag"
  docker image prune -f >/dev/null
  cmd_ps
  print_urls
}

cmd_down() {
  require_env
  say "Dừng stack (GIỮ NGUYÊN dữ liệu trong volume mysql-data)"
  dc down
}

# Xoá cả dữ liệu — phải import lại dump sau đó.
cmd_destroy() {
  require_env
  warn "Lệnh này XOÁ volume mysql-data: toàn bộ DB accounting trong Docker sẽ mất."
  warn "Import lại từ ${DUMP_DEFAULT} mất hàng chục phút."
  confirm "Xác nhận xoá?" || die "Đã huỷ."
  dc down -v
  say "Đã xoá container + volume."
}

cmd_restart() {
  require_env
  if [ "$#" -gt 0 ]; then
    say "Restart service: $*"
    dc restart "$@"
  else
    say "Restart toàn bộ stack"
    dc restart
  fi
}

cmd_ps() {
  require_env
  dc ps
}

cmd_logs() {
  require_env
  dc logs -f --tail=200 "$@"
}

# Mở mysql client trong container (không cần cài mysql trên host).
cmd_mysql() {
  require_env
  local db
  db="$(env_val DB_NAME)"
  dc exec mysql sh -c "mysql -u root -p\"\$MYSQL_ROOT_PASSWORD\" ${db:-accounting}"
}

print_urls() {
  local fe_port be_port mysql_port
  fe_port="$(env_val FE_PORT)"
  be_port="$(env_val BE_PORT)"
  mysql_port="$(env_val MYSQL_PORT)"
  echo
  say "FE      http://localhost:${fe_port:-3000}"
  say "BE      http://localhost:${be_port:-8080}/actuator/health"
  say "MySQL   127.0.0.1:${mysql_port:-13306}"
  echo
  say "BE mất khoảng 1 phút để Flyway validate migration. Theo dõi: ./deploy.sh logs be"
}

# ---------- import dump ----------
#
# Vì sao không dùng /docker-entrypoint-initdb.d: dump ~2.7 GB, để entrypoint tự chạy thì lần
# khởi động đầu treo im lặng hàng chục phút không có tiến độ, và fail giữa đường thì bắt buộc
# xoá volume làm lại. Import tách riêng thì thấy log, chạy lại được, và stop BE trước để
# Flyway không đụng vào bảng đang bị dump DROP/CREATE.
cmd_import_db() {
  require_env
  local dump="${1:-$DUMP_DEFAULT}"

  [ -f "$dump" ] || die "Không thấy file dump: $dump
  Trên server: scp file accounting_data.sql vào $(pwd)/doc/ (thư mục doc/ bị .gitignore nên
  git pull KHÔNG mang theo file này)."

  # Đường dẫn trong container: compose mount ./doc → /dump (read-only).
  case "$dump" in
  doc/* | ./doc/*) ;;
  *) die "Dump phải nằm trong thư mục doc/ (đó là thư mục được mount vào container). Hiện tại: $dump" ;;
  esac
  local in_container="/dump/$(basename "$dump")"

  local size
  size="$(du -h "$dump" | cut -f1)"
  say "Dump: $dump ($size) → container: $in_container"

  say "Đảm bảo MySQL đang chạy và healthy"
  dc up -d mysql
  wait_for_mysql

  local db table_count
  db="$(env_val DB_NAME)"
  db="${db:-accounting}"
  table_count="$(mysql_query "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${db}';")"

  if [ "${table_count:-0}" -gt 0 ]; then
    warn "Schema '${db}' đang có ${table_count} bảng."
    warn "Dump có sẵn DROP TABLE IF EXISTS nên import lại sẽ GHI ĐÈ toàn bộ dữ liệu hiện tại."
    confirm "Tiếp tục import?" || die "Đã huỷ."
  fi

  # BE đang chạy sẽ giữ connection và Flyway có thể migrate vào giữa lúc dump đang DROP bảng.
  say "Tạm dừng BE và FE trong lúc import"
  dc stop be fe >/dev/null 2>&1 || true

  say "Bắt đầu import — file 2.7 GB thường mất 20-60 phút tuỳ ổ đĩa. Đừng đóng terminal."
  local started
  started="$(date +%s)"
  progress_watcher "$db" &
  local watcher=$!
  # shellcheck disable=SC2064
  trap "kill $watcher 2>/dev/null || true" EXIT

  # -T: không cấp TTY, cần thiết khi chạy không tương tác (CI).
  # --binary-mode: dump có cột _binary (bit(1)) nên client không được diễn giải escape.
  if dc exec -T mysql sh -c \
    "mysql -u root -p\"\$MYSQL_ROOT_PASSWORD\" --binary-mode --max-allowed-packet=512M < '$in_container'"; then
    kill "$watcher" 2>/dev/null || true
    trap - EXIT
    local elapsed=$(($(date +%s) - started))
    say "Import xong sau $((elapsed / 60))m$((elapsed % 60))s"
  else
    kill "$watcher" 2>/dev/null || true
    trap - EXIT
    die "Import THẤT BẠI. Xem log: ./deploy.sh logs mysql"
  fi

  say "Kết quả trong schema '${db}':"
  mysql_query "SELECT COUNT(*) AS tables_count FROM information_schema.tables WHERE table_schema='${db}';"
  mysql_query "SELECT COUNT(*) AS flyway_rows, MAX(version) AS latest_version FROM ${db}.flyway_schema_history;"

  say "Khởi động lại BE và FE"
  dc up -d be fe
  print_urls
}

wait_for_mysql() {
  local i
  for i in $(seq 1 60); do
    if dc exec -T mysql sh -c 'mysqladmin ping -h 127.0.0.1 -u root --password="$MYSQL_ROOT_PASSWORD" --silent' >/dev/null 2>&1; then
      say "MySQL đã sẵn sàng"
      return 0
    fi
    printf '.'
    sleep 3
  done
  echo
  die "MySQL không lên sau 3 phút. Xem log: ./deploy.sh logs mysql"
}

mysql_query() {
  dc exec -T mysql sh -c "mysql -u root -p\"\$MYSQL_ROOT_PASSWORD\" -N -B -e \"$1\"" 2>/dev/null
}

# In tiến độ mỗi phút: số bảng đã tạo + dung lượng data đã ghi. Không có tổng chính xác để so
# (dump là text, kích thước trên đĩa của InnoDB khác) nên đây là chỉ dấu "vẫn đang chạy".
progress_watcher() {
  local db="$1"
  while true; do
    sleep 60
    local stat
    stat="$(mysql_query "SELECT CONCAT(COUNT(*), ' bảng, ', ROUND(SUM(data_length+index_length)/1024/1024/1024, 2), ' GB') FROM information_schema.tables WHERE table_schema='${db}';" || true)"
    [ -n "$stat" ] && printf '\033[0;90m    ... %s (%s)\033[0m\n' "$stat" "$(date +%H:%M:%S)"
  done
}

cmd_help() {
  cat <<'EOF'
CostMatch — điều khiển stack Docker

  ./deploy.sh up                 Build image còn thiếu + khởi động MySQL, BE, FE
  ./deploy.sh rebuild            Build lại toàn bộ image từ code hiện tại rồi thay container
                                 (đây là lệnh .gitlab-ci.yml gọi trên server)
  ./deploy.sh down               Dừng stack, GIỮ dữ liệu DB
  ./deploy.sh destroy            Dừng stack và XOÁ volume DB (hỏi xác nhận)
  ./deploy.sh restart [service]  Restart tất cả, hoặc một service (mysql|be|fe)
  ./deploy.sh ps                 Trạng thái container
  ./deploy.sh logs [service]     Xem log realtime
  ./deploy.sh mysql              Mở mysql client trong container
  ./deploy.sh import-db [file]   Import dump vào MySQL trong Docker
                                 (mặc định doc/accounting_data.sql, file phải nằm trong doc/)

Lần đầu chạy:
  cp .env.docker.example .env    # sửa MYSQL_ROOT_PASSWORD, DB_PASSWORD
  ./deploy.sh up
  ./deploy.sh import-db
EOF
}

# ---------- dispatch ----------
case "${1:-help}" in
up) shift && cmd_up "$@" ;;
rebuild) shift && cmd_rebuild "$@" ;;
down) shift && cmd_down "$@" ;;
destroy) shift && cmd_destroy "$@" ;;
restart) shift && cmd_restart "$@" ;;
ps) shift && cmd_ps "$@" ;;
logs) shift && cmd_logs "$@" ;;
mysql) shift && cmd_mysql "$@" ;;
import-db | import) shift && cmd_import_db "$@" ;;
help | -h | --help) cmd_help ;;
*) die "Lệnh không hợp lệ: $1  (xem ./deploy.sh help)" ;;
esac
