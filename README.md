<div align="center">

# WhatToEat Server

WhatToEat（App） / 对策选饭（Web）的后端服务，为 Android、iOS 与网页客户端提供校园美食、菜品及点评相关的数据接口。

|                                                                       移动端（App）                                                                        |                                                                                    网页端（Web）                                                                                     |
|:----------------------------------------------------------------------------------------------------------------------------------------------------------:|:------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------:|
| [![WhatToEat App](https://img.shields.io/badge/WhatToEat-App-2b5b9e?logo=github&logoColor=white&style=plastic)](https://github.com/wte-pick/whattoeat-app) | [![对策选饭 Web](https://img.shields.io/badge/%E5%AF%B9%E7%AD%96%E9%80%89%E9%A5%AD-Web-2e7d32?logo=github&logoColor=white&style=plastic)](https://github.com/wte-pick/duice-xuanfan) |

</div>

> [!TIP]
> 如果你是想直接使用选饭的同学，请前往上方的 **WhatToEat（App）** 或 **对策选饭（Web）**；本仓库为后端服务源码。

## 主要功能

- **客户端与点评体验**：菜品与档口查询、用户投稿菜品、评分/评论及投票、账号注册、密码登录与邮箱验证码登录
- **校园与运营管理**：校区、建筑与地点管理，档口、铺位及档口分类管理，用户投稿内容审核，邀请码与管理员操作审计
- **通用能力**：中英文国际化响应与参数校验

## 技术栈与基础设施

- 基于 **Java 21**（旧） + **Kotlin**（新） 与 **Spring Boot 4** 构建，使用 **Redis** 与 **Flyway** 管理缓存和数据库迁移
- 兼容 **MySQL** 和 **PostgreSQL**，你可以任选其一，后续也可以低成本迁移

## 部署

- **部署指南**：参见 [deploy/README.md](deploy/README.md)（数据库初始化 [deploy/sql/README.md](deploy/sql/README.md)、密钥生成 [deploy/keys/README.md](deploy/keys/README.md) 与启动方式）
- **环境变量模板**：参见 [.env.example](.env.example)

### 编译与打包

仅验证编译
```bash
./mvnw clean compile
```

打包可执行 JAR（测试依赖本地/容器环境，打包时可跳过测试）
```bash
./mvnw clean package -DskipTests
```

完整打包可执行 JAR 、部署脚本与文档
```bash
./package.sh
```

### 测试说明

完整测试
```bash
./mvnw test
```

集成测试依赖 **Docker / Testcontainers**，因此需先装好 Docker

若未配置全部的环境变量，需要手动排除 ApplicationTests ，否则会因为缺少环境变量而失败
```bash
./mvnw test -Dtest='*,!WhattoeatServerApplicationTests'
```

## 望周知

- 本项目为 WhatToEat（App） / 对策选饭（Web）提供数据服务
- 请勿上传与校园食物无关或非法的内容

## 开源协议

Copyright © 2026 RuBP135 and contributors.

除另有说明的第三方内容外，本项目采用 **GNU General Public License v3.0 only**（SPDX：`GPL-3.0-only`）授权，完整条款见 [LICENSE](LICENSE)。

允许商业使用、修改和再分发。分发本项目或基于本项目的衍生作品时，须遵守 GPL-3.0 的要求，包括按协议提供对应源码、保留版权与许可声明，并注明修改。

本项目不提供任何担保，详见许可证。第三方依赖及另有声明的第三方文件仍适用各自的许可证。
