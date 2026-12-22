#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
shopt -s globstar nullglob

deploy_files=(deploy/**/*)
if [[ -L deploy || ${#deploy_files[@]} -eq 0 ]]; then
    printf '错误：deploy/ 目录不存在、为空或为符号链接\n' >&2
    exit 1
fi

files=()
for file in README.md LICENSE .env.example "${deploy_files[@]}"; do
    [[ $file == deploy/* && -d $file && ! -L $file ]] && continue
    if [[ ! -f $file || -L $file ]]; then
        printf '错误：缺少部署文件或文件为符号链接：%s\n' "$file" >&2
        exit 1
    fi
    case ${file,,} in
        *.key|*.pem|*.p12|*.pfx|*.jks)
            printf '错误：部署目录中存在疑似密钥文件：%s\n' "$file" >&2
            exit 1
            ;;
    esac
    files+=("$file")
done

./mvnw clean package -DskipTests

jars=(target/whattoeat-server-*.jar)
if (( ${#jars[@]} != 1 )); then
    printf '错误：预期在 target/ 中找到一个可执行 JAR，实际找到 %d 个\n' "${#jars[@]}" >&2
    exit 1
fi
jar=${jars[0]##*/}
name=${jar%.jar}

tar -czf "target/$name.tar.gz" --owner=0 --group=0 --numeric-owner \
    --transform='s|^whattoeat-server-[^/]*\.jar$|whattoeat-server.jar|' \
    --transform="s|^|$name/|" "${files[@]}" -C target "$jar"

mkdir -p dist
mv -T -- "target/$name.tar.gz" "dist/$name.tar.gz"
printf '已生成：%s/dist/%s.tar.gz\n' "$PWD" "$name"
