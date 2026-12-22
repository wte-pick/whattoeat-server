#!/usr/bin/env bash
set -euo pipefail
umask 077

if [[ $# -eq 1 && ( $1 == '-h' || $1 == '--help' ) ]]; then
    printf '用法：%s <密钥目录>\n' "$0"
    exit 0
fi

if [[ $# -ne 1 || -z $1 || $1 == -* ]]; then
    printf '用法：%s <密钥目录>\n' "$0" >&2
    exit 2
fi

fail() {
    printf '错误：%s\n' "$1" >&2
    exit 1
}

is_safe_path() {
    local LC_ALL=C
    [[ $1 =~ ^/[a-zA-Z0-9._/-]+$ ]]
}

command -v openssl >/dev/null || fail '请先安装 OpenSSL'
directory=$(realpath -m -- "$1")
is_safe_path "$directory" || fail '密钥目录路径只能包含英文字符、数字和 ._/-'

parent=$directory
while [[ $parent != / ]]; do
    [[ ! -e "$parent/.git" ]] || fail '请将密钥保存在 Git 仓库之外'
    parent=$(dirname -- "$parent")
done

mkdir -p -- "$directory"
cd -P -- "$directory"
is_safe_path "$PWD" || fail '密钥目录路径只能包含英文字符、数字和 ._/-'
directory_mode=$(stat -c %a -- .)
(( (8#$directory_mode & 0022) == 0 )) || fail '密钥目录不允许组或其他用户写入'

symmetric_keys=(email-encryption.key email-hmac.key cursor-encryption.key)
files=(jwt-private.pem jwt-public.pem "${symmetric_keys[@]}")
for file in "${files[@]}"; do
    if [[ -e $file || -L $file ]]; then
        fail "$PWD/$file 已存在，未生成任何密钥"
    fi
done

# 密钥先写入临时目录
stage=$(mktemp -d .whattoeat-keys.XXXXXXXXXX)
complete=false
cleanup() {
    local file
    for file in "${files[@]}"; do
        if [[ $complete == false && ! -L $file && $file -ef "$stage/$file" ]]; then
            unlink -- "$file"
        fi
        if [[ -f "$stage/$file" ]]; then
            unlink -- "$stage/$file"
        fi
    done
    rmdir -- "$stage"
}
# 退出时候清理
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
trap 'exit 129' HUP

stage_mode=$(stat -c %a -- "$stage")
(( (8#$stage_mode & 0777) == 0700 )) || fail '目标文件系统无法限制目录权限'
openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:prime256v1 -out "$stage/jwt-private.pem"
openssl pkey -in "$stage/jwt-private.pem" -pubout -out "$stage/jwt-public.pem"
for file in "${symmetric_keys[@]}"; do
    openssl rand -base64 -out "$stage/$file" 32
done

for file in "${files[@]}"; do
    chmod 600 "$stage/$file"
    ln -T -- "$stage/$file" "$file"
done
complete=true

printf 'export JWT_PRIVATE_KEY_LOCATION=%q\n' "file:$PWD/jwt-private.pem"
printf 'export JWT_PUBLIC_KEY_LOCATION=%q\n' "file:$PWD/jwt-public.pem"
printf 'export ACCOUNT_EMAIL_ENCRYPTION_KEY_LOCATION=%q\n' "file:$PWD/email-encryption.key"
printf 'export ACCOUNT_EMAIL_HMAC_KEY_LOCATION=%q\n' "file:$PWD/email-hmac.key"
printf 'export CURSOR_ENCRYPTION_KEY_LOCATION=%q\n' "file:$PWD/cursor-encryption.key"
