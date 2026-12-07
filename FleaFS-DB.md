
# FleaFS 分库分表

## FleaFS 相关库
|  库名          |  中文描述     |  初始化脚本    | 
|--------------- |---------------| ---------------| 
|  fleafs        |  FleaFS主库   | 详见[sql/01_create_databases.sql](sql/01_create_databases.sql)建库、[sql/02_fleafs_init.sql](sql/02_fleafs_init.sql)建表与种子数据|
|  fleafs1       |  FleaFS分库1  | 详见[sql/03_fleafs_sharding_init.sql](sql/03_fleafs_sharding_init.sql)|
|  fleafs2       |  FleaFS分库2  | 详见[sql/03_fleafs_sharding_init.sql](sql/03_fleafs_sharding_init.sql)|
|  fleafs3       |  FleaFS分库3  | 详见[sql/03_fleafs_sharding_init.sql](sql/03_fleafs_sharding_init.sql)|
|  fleafs4       |  FleaFS分库4  | 详见[sql/03_fleafs_sharding_init.sql](sql/03_fleafs_sharding_init.sql)|
|  fleafsconfig  |  FleaFS配置库（Flea框架配置库）  | 建表详见 flea-framework 的 flea-core/fleaconfig.sql；FleaFS业务配置数据详见[sql/04_fleafsconfig_init.sql](sql/04_fleafsconfig_init.sql)|
|  fleaauth      |  Flea授权库（Flea框架授权库）    | 建表与初始数据详见 flea-framework 的 flea-auth/fleaauth.sql|

> 执行顺序、分片规则、校验 SQL 与环境差异详见 [sql/README.md](sql/README.md)。

## FleaFS 相关表
|  表名（NN: 2位16进制数，小写）  |  中文描述                             |
|-------------------------- |---------------------------------------|  
|  flea_file_info_NN        |  flea文件信息表                        |
|  flea_file_attr_NN        |  flea文件属性表                        |
|  flea_file_version_NN     |  flea文件版本表（记录文件历史版本信息） |
|  flea_token_info_NN   	|  flea鉴权信息表                        |
|  flea_file_category       |  flea文件类目表（与文件授权访问相关）   |
|  flea_category_attr       |  flea类目属性表                        |

> 分库路由：`fleafs` + (`parseInt(fileId 末位, 16) % 4 + 1`)，即 `fleafs1`~`fleafs4`；分表后缀取 fileId（`flea_token_info` 取 tokenId）末两位小写。
> 主库 `fleafs` 中的 `flea_file_info` 等 4 张无后缀表是分表模板，仅供 `03` 脚本 `CREATE TABLE ... LIKE` 使用，运行期不读写；`flea_file_category` 与 `flea_category_attr` 不分表，只在主库。

## FleaFS 配置数据（fleafsconfig 库）
|  表名                              |  中文描述                       |  FleaFS 配置数据                                       |
|----------------------------------- |--------------------------------|--------------------------------------------------------|
|  flea_config_data                  |  Flea配置数据表                  |  `TOKEN_EXPIRY_CONFIG`（TOKEN失效分钟数）                 |
|  flea_jersey_resource              |  Flea Jersey资源定义表            |  upload、download、update、delete、version、search        |
|  flea_jersey_res_service           |  Flea Jersey资源服务定义表        |  各资源的鉴权与业务服务（共10个）                          |
|  flea_jersey_res_client            |  Flea Jersey资源客户端定义表      |  对应服务的客户端调用定义（共10个）                        |

## FleaFS 应用配置（flea-config.xml）
|  配置项集            |  配置项      |  中文描述                    |
|--------------------- |-------------|-----------------------------|
|  flea-fs-config      |  es_hosts    |  ElasticSearch集群地址       |

> ElaticSearch集群地址支持多节点，格式为 `host:port`，多个节点以逗号分隔，如 `127.0.0.1:9200,127.0.0.2:9200`；
> 未配置时默认使用 `127.0.0.1:9200`。