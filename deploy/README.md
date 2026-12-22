# 部署指南

本说明面向服务端部署，汇总所需环境、初始化步骤与启动方式

## 环境要求

- **Java 21**（JRE 或 JDK 21）
- **MySQL** 或 **PostgreSQL**
- **Redis**
- **SMTP 邮箱服务**（用于发送注册与登录验证码）

## 初始化步骤

### 1. 准备数据库

按 [deploy/sql/README.md](sql/README.md) 创建数据库。服务启动时会通过 Flyway 自动完成建表与迁移

如需预置默认档口分类，可在服务首次启动完成建表后按对应数据库执行：

- MySQL：[deploy/sql/default-data/mysql/stall-categories.sql](sql/default-data/mysql/stall-categories.sql)
- PostgreSQL：[deploy/sql/default-data/postgresql/stall-categories.sql](sql/default-data/postgresql/stall-categories.sql)

### 2. 生成服务端密钥

按 [deploy/keys/README.md](keys/README.md) 在安全的目录中生成一套密钥文件：

```bash
./deploy/keys/generate.sh /etc/whattoeat/keys
```

### 3. 配置环境变量

复制解压目录中的 [`.env.example`](../.env.example) 为 `.env` ，置于安全的目录中并填写配置

生产部署应将 `SPRING_PROFILES_ACTIVE` 设为 `prod`


> 应用本身不会自动读取 `.env` 文件，启动前需要通过 Shell 导出或服务管理器将变量注入进程环境

如
```ini
[Service]
EnvironmentFile=/etc/whattoeat/.env
```
