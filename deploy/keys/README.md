# 服务端密钥

同一环境的所有实例共用一套密钥，重启、升级或迁移时沿用原件

## 生成密钥

先由管理员创建 `/etc/whattoeat/keys` 目录，将目录所有者设置为运行 WhatToEat Server 服务的用户，权限设置为 `700`。

然后切换到该用户，在项目根目录执行以下脚本：

```bash
./deploy/keys/generate.sh /etc/whattoeat/keys
```

目标目录下任一密钥文件已存在时，脚本会直接报错退出，不会覆盖

## 环境变量与格式要求

将以下 5 个环境变量配置到服务进程中：

```bash
export JWT_PRIVATE_KEY_LOCATION=file:/etc/whattoeat/keys/jwt-private.pem
export JWT_PUBLIC_KEY_LOCATION=file:/etc/whattoeat/keys/jwt-public.pem
export ACCOUNT_EMAIL_ENCRYPTION_KEY_LOCATION=file:/etc/whattoeat/keys/email-encryption.key
export ACCOUNT_EMAIL_HMAC_KEY_LOCATION=file:/etc/whattoeat/keys/email-hmac.key
export CURSOR_ENCRYPTION_KEY_LOCATION=file:/etc/whattoeat/keys/cursor-encryption.key
```

如果手动或通过密钥管理系统提供文件，需满足以下格式（三个 `.key` 必须独立生成，不可复用）：

| 文件                    | 所需格式                                                               | 用途                       |
|-------------------------|------------------------------------------------------------------------|----------------------------|
| `jwt-private.pem`       | P-256 未加密 PKCS#8 PEM，标记为 `PRIVATE KEY`                          | 签发 JWT                   |
| `jwt-public.pem`        | 对应的 P-256 公钥，X.509 SubjectPublicKeyInfo PEM，标记为 `PUBLIC KEY` | 校验 JWT                   |
| `email-encryption.key`  | 32 字节随机值，标准 Base64 编码                                        | 加密账户邮箱               |
| `email-hmac.key`        | 32 字节随机值，标准 Base64 编码                                        | 邮箱查找、查重及验证码校验 |
| `cursor-encryption.key` | 32 字节随机值，标准 Base64 编码                                        | 加解密分页游标             |

## 更换或丢失影响

- `email-encryption.key`：丢失会导致已有邮箱密文无法解密
- `email-hmac.key`：直接更换会影响已有账户查找与邮箱查重（恢复数据库时需与原邮箱密钥配套）
- `jwt-private.pem` / `jwt-public.pem`：更换会导致现有访问令牌与刷新令牌失效
- `cursor-encryption.key`：更换会导致现有分页游标失效，客户端需重新分页
