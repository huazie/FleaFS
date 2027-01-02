# FleaFS 数据库初始化脚本

脚本按编号顺序执行，每个脚本自含库名，无需手工指定默认库。`04` 写入的是框架表中的数据，需先完成下方「框架库前置」建表。

| 编号 | 脚本 | 目标库 | 内容 | 可重复执行 |
|------|------|--------|------|------------|
| 01 | `01_create_databases.sql` | 无 | 建 `fleafs`、`fleafs1`~`fleafs4`、`fleafsconfig`、`fleaauth` | 是（`IF NOT EXISTS`） |
| 02 | `02_fleafs_init.sql` | `fleafs` | 类目表 + 4 张分表模板 + 最小可用种子数据 | 否（含 `DROP TABLE`） |
| 03 | `03_fleafs_sharding_init.sql` | `fleafs1`~`fleafs4` | 存储过程批量建 4 类 × 64 分片号 = 每库 256 张分表 | 否（含 `DROP TABLE`） |
| 04 | `04_fleafsconfig_init.sql` | `fleafsconfig` | TOKEN 失效配置 + Jersey 资源/服务/客户端注册 | 是（无 `DROP`） |

## 执行方式

```bash
# 逐库执行（推荐，出错即停）
mysql -uroot -p --default-character-set=utf8 < sql/01_create_databases.sql
mysql -uroot -p --default-character-set=utf8 < sql/02_fleafs_init.sql
mysql -uroot -p --default-character-set=utf8 < sql/03_fleafs_sharding_init.sql
mysql -uroot -p --default-character-set=utf8 < sql/04_fleafsconfig_init.sql

# 一键执行 FleaFS 自身的库表（04 依赖框架表结构，需在其后单独执行）
for f in sql/0[123]*.sql; do echo "-> $f"; mysql -uroot -p --default-character-set=utf8 < "$f" || break; done
```

在 MySQL 客户端内可用 `source`：

```sql
source sql/01_create_databases.sql;
source sql/02_fleafs_init.sql;
source sql/03_fleafs_sharding_init.sql;
source sql/04_fleafsconfig_init.sql;
```

> `03` 建 1024 张表，耗时数十秒到数分钟都属正常（本机 MySQL 5.5.38 / Windows 实测约 3 分钟）；结尾两条 `SELECT` 是自检结果，见下。

## 框架库前置

`fleafsconfig` 与 `fleaauth` 的表结构由 flea-framework 提供，且这两个脚本自身不含 `USE`，需显式指定库名执行：

```bash
mysql -uroot -p --default-character-set=utf8 fleafsconfig < flea-framework/flea-core/fleaconfig.sql
mysql -uroot -p --default-character-set=utf8 fleaauth     < flea-framework/flea-auth/fleaauth.sql
```

授权数据（系统账号、用户组等）是类目级授权校验的前提，`AUTH_CHECK_MODE` 非 0 时必须有对应数据，否则请求被拦截。

## 服务端地址

FleaFS 是打成 war 部署在容器里的，端口由容器决定，仓库内唯一的地址配置是 `flea_jersey_res_client.resource_url`（`sql/04_fleafsconfig_init.sql`，脚本按 `http://localhost:8088/fleafs` 写）。换端口或域名改那 10 行后重跑 `04`（`ON DUPLICATE KEY UPDATE` 会覆盖），再清理 Flea 缓存或重启应用生效；已有环境也可只更新库里的值：

```sql
UPDATE `fleafsconfig`.`flea_jersey_res_client`
   SET `resource_url` = 'http://localhost:8088/fleafs'
 WHERE `resource_url` <> 'http://localhost:8088/fleafs';
```

## 分片规则

| 维度 | 规则 | 配置来源 |
|------|------|----------|
| 分库 | `fleafs` + (`parseInt(fileId 末位, 16) % 4 + 1`)，即 `fleafs1`~`fleafs4` | [flea-lib-split.xml](../fleafs-config/src/main/resources/flea/db/flea-lib-split.xml) |
| 分表 | 模板表名 + `_` + `fileId`（`tokenId`）末两位**小写**十六进制 | [flea-table-split.xml](../fleafs-config/src/main/resources/flea/db/flea-table-split.xml) |
| 分布 | 末位 `0/4/8/c` → `fleafs1`，`1/5/9/d` → `fleafs2`，`2/6/a/e` → `fleafs3`，`3/7/b/f` → `fleafs4` | `HEX_NUM` 分库转换 |

`fleafs` 库中的 `flea_file_info` / `flea_file_attr` / `flea_file_version` / `flea_token_info` 是无后缀模板表，只作为 `03` 里 `CREATE TABLE ... LIKE` 的结构来源，运行期不会读写；改表结构只需改 `02`，重跑 `03` 即可同步（会清空分表数据）。

## 校验

```sql
-- 每个分库 256 张分表、四个分库共 1024 张
SELECT TABLE_SCHEMA, COUNT(*) AS tables_count
  FROM information_schema.TABLES
 WHERE TABLE_SCHEMA IN ('fleafs1','fleafs2','fleafs3','fleafs4')
   AND TABLE_NAME REGEXP BINARY '_[0-9a-f]{2}$'
 GROUP BY TABLE_SCHEMA;

-- 应为 0 行：凡不以「_ + 两位小写十六进制」结尾的都是残留；旧脚本的 HEX() 产出大写后缀，Linux 下运行期取不到。
-- 不要写成 REGEXP '_[0-9A-F]{2}$'——字符类里的 0-9 会连纯数字后缀（如 _03）一起匹配，把正常分表误报成残留。
SELECT TABLE_SCHEMA, TABLE_NAME FROM information_schema.TABLES
 WHERE TABLE_SCHEMA IN ('fleafs1','fleafs2','fleafs3','fleafs4')
   AND TABLE_NAME NOT REGEXP BINARY '_[0-9a-f]{2}$';

-- 种子数据就位即可验证上传链路
SELECT category_id, category_code, encrypt_type, max_file_size, operation_state FROM fleafs.flea_file_category;
SELECT attr_code, attr_value FROM fleafs.flea_category_attr;
```

## 从旧脚本迁移

`fleafs.sql` / `fleafs1.sql`~`fleafs4.sql`（Navicat 导出，无建库与 `USE`、无种子数据、分表后缀用 `HEX()` 生成大写）已由上面四个编号脚本取代：

- 分库脚本由 4 份重复 DDL 合并为 1 份存储过程，库数量只在 `flea-lib-split.xml` 与 `03` 的循环上界两处约定；
- 分表后缀改为小写，与框架 `TWO` 规则一致。已有环境的库若是大写后缀，需在区分大小写的 Linux 上重建分表（`03` 会新建小写表，大写旧表成为残留，确认无数据后自行 `DROP`）；
- 全新环境按 01→04 顺序执行即可；已有数据的环境**不要**直接重跑 `02`/`03`，两者含 `DROP TABLE`。

## 环境差异

- `utf8` 在 MySQL 8.0 中等价于 `utf8mb3`，脚本沿用框架建表口径以保持一致；若业务需要存 4 字节字符（如 emoji 文件名），需连同框架脚本一起改为 `utf8mb4`。
- Linux 默认 `lower_case_table_names=0`（表名区分大小写），Windows/macOS 默认不区分；本套脚本按小写生成，两类环境都可用。
- MySQL 5.7+，连接信息在 [flea-config.xml](../fleafs-config/src/main/resources/flea/flea-config.xml) 与各 `META-INF/fleafs*-persistence.xml`。
