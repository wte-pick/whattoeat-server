## 初始化数据库说明：

### 创建数据库
如果使用的数据库是 MySQL，应当指定字符集 `utf8mb4` 和排序规则 `utf8mb4_0900_bin`

像这样：
#### MySQL:

```mysql
CREATE DATABASE whattoeat
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_bin;
```

#### PostgreSQL:

```postgresql
CREATE DATABASE whattoeat;
```
### 建表

数据库表使用了 flyway 进行统一管理，服务器启动的时候会自动完成建表和迁移，所以你什么都不用做

### 插入初始数据（可选）

在服务首次启动、Flyway 自动建表完成后，可按所用数据库在目标库中执行对应目录下的 SQL 脚本：

- MySQL：`deploy/sql/default-data/mysql/`
- PostgreSQL：`deploy/sql/default-data/postgresql/`
