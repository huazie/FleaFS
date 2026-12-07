# FleaFS
[![Flea Framework](https://img.shields.io/badge/flea--framework-2.0.0-green?style=flat)](https://github.com/huazie/flea-framework) [![license](https://img.shields.io/badge/license-MIT-orange)](https://github.com/Huazie/FleaFS/blob/main/LICENSE) [![GitHub Repo stars](https://img.shields.io/github/stars/Huazie/FleaFS?style=flat)](https://github.com/Huazie/FleaFS/stargazers)

Flea File Server, built on [Flea Framework](https://github.com/huazie/flea-framework), supports access from various authorized systems and provides distributed file management with unified authorized access.

[中文说明/Chinese Documentation](README.md)

## Features

| Feature | Description |
|---------|-------------|
| File Upload | Upload files with an optional file category and optional file attributes |
| File Download | Download by file ID or token, with optional content encryption/decryption |
| File Update | Update file content and attributes, with historical versions recorded automatically |
| File Delete | Delete a specific version or all versions of a file by file ID |
| File Search | Cross-category file search based on ElasticSearch |
| Version Query | Query the historical version information of a file |
| Category Management | File category management with category-level auth check and operation state control |

## Architecture

1. FastDFS [Distributed File Storage]
2. ElasticSearch [File Indexing and Flexible Search]
3. Flea Framework (v2.0.0)
   > Flea Auth (Unified authorization: system user, operation user and user group checks)

   > Flea Cache (Integrates MemCached and Redis)

   > Flea DB (JPA implementation of split databases and split tables, based on EclipseLink)

   > Flea Jersey (RESTful web services based on Jersey, with auth check filter chain)
4. MySQL [Split databases and split tables for the file server, see [FleaFS-DB.md](FleaFS-DB.md)]
5. Spring [Dependency Injection, JPA Transaction Management, Cache Management]

## Modules

| Module | Description |
|--------|-------------|
| fleafs-common | Common definitions such as constants (`FleaFSConstants`) and operate type enums |
| fleafs-pojo | Request and response POJO definitions for each interface |
| fleafs-repository | Data access layer, entity DAO/SV wrappers, supporting split databases and split tables |
| fleafs-business | Business service implementations: six modules (upload / download / update / delete / version / search) + the auth check module |
| fleafs-config | Framework and application configuration: `flea-config.xml`, Jersey filter chain definitions, i18n resources |
| fleafs-web | Web application entry: Jersey resource interfaces, request filters, packaging and deployment |

## File Management Auth Check

FleaFS performs unified checks on each file management request through the filter chain:

```
DataPreCheckFilter(order=1) → AuthCheckFilter(order=2, Flea Framework) → FleaFSAuthCheckFilter(order=3, FleaFS)
```

`FleaFSAuthCheckFilter` performs the category-level check in three steps:

1. **Resource code validation**: the requested resource code must be registered in `flea_jersey_resource`;
2. **Category existence and operation state check**: check whether the operation is enabled via the corresponding bit of `flea_file_category.operation_state`;
3. **Category-level auth check**: determine whether to check system users, operation users and user groups according to the bit value of the category attribute `AUTH_CHECK_MODE`.

`AUTH_CHECK_MODE` is a bit flag:

| Bit Value | Meaning |
|-----------|---------|
| `0` | No check needed |
| `1` (bit0) | Check system users |
| `2` (bit1) | Check operation users |
| `3` | Check both system users and operation users |

Category attribute codes support a `_<operation index>` (1~6) suffix, so the auth check mode can be configured separately for the six operations (upload / download / update / delete / search / version). The suffixed value takes priority; otherwise it falls back to the common value.

## Database

See [FleaFS-DB.md](FleaFS-DB.md) for the split database/table design. The numbered initialization scripts in the [sql](sql/) directory must be run in order (details in [sql/README.md](sql/README.md), Chinese only):

| Script | Target database | Content |
|--------|-----------------|---------|
| `01_create_databases.sql` | - | Creates all databases below (utf8) |
| `02_fleafs_init.sql` | `fleafs` | Category tables + sharding template tables + minimal seed data |
| `03_fleafs_sharding_init.sql` | `fleafs1` ~ `fleafs4` | Stored procedure creating the split tables (256 per database) |
| `04_fleafsconfig_init.sql` | `fleafsconfig` | TOKEN expiry config + Jersey resource registration |

- `fleafs`: main database (global tables such as file categories, plus 4 unsuffixed template tables)
- `fleafs1` ~ `fleafs4`: 4 split databases, where `flea_file_info` / `flea_file_attr` / `flea_file_version` / `flea_token_info` are split into tables by a 2-digit hexadecimal sharding number
- `fleafsconfig`: Flea framework configuration database (Jersey resource registration, config data)
- `fleaauth`: Flea authorization database (users, roles, privileges, functions)

## Quick Start

### Requirements

- JDK 1.8+
- Maven 3.x
- MySQL 5.7+
- FastDFS cluster
- ElasticSearch cluster (defaults to `127.0.0.1:9200` if not configured)

### Build

```bash
mvn clean install -Dmaven.test.skip=true
```

### Database Initialization

1. Run the FleaFS-side scripts in the [sql](sql/) directory in order:

```bash
for f in sql/0[123]*.sql; do echo "-> $f"; mysql -uroot -p --default-character-set=utf8 < "$f" || break; done
```

   > `02`/`03` contain `DROP TABLE` statements; re-running them clears the tables.
2. Run flea-framework's `flea-core/fleaconfig.sql` against the `fleafsconfig` database (and `flea-auth/fleaauth.sql` against `fleaauth`) to create the framework table structures;
3. Seed the `fleafsconfig` business data with `sql/04_fleafsconfig_init.sql`.

### Application Configuration

The application configuration is centralized in `fleafs-config/src/main/resources/flea/flea-config.xml`:

- `mysql-*` config item sets: database connection information;
- `flea-fs-config` / `es_hosts`: ElasticSearch cluster addresses. Multiple nodes are separated by commas, defaulting to `127.0.0.1:9200` if not configured (restart the application after changing).

> Note: Jersey resources/services/clients are loaded from the `fleafsconfig` database at runtime. New resource interfaces must be registered in the configuration database first.

## License

This project is open source under the MIT License - see the [LICENSE](LICENSE) file for details.
