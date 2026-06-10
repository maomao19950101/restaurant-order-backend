# 🍽️ 餐厅扫码订餐系统 - 后端

基于 Spring Boot 3.2 + MyBatis-Plus 的餐厅点餐系统后端服务。

## 📦 项目结构

```
└── server/         # Spring Boot 后端服务
    ├── src/
    │   └── main/
    │       ├── java/        # Java 源码
    │       └── resources/
    │           ├── application.yml
    │           └── db/      # 数据库初始化脚本
    └── pom.xml
```

## 🚀 快速开始

```bash
cd server

# 使用 Maven 打包
./mvnw clean package -DskipTests

# 运行
java -jar target/restaurant-server-1.0.0.jar
```

## 🛠️ 技术栈

- **框架**: Spring Boot 3.2.5
- **ORM**: MyBatis-Plus 3.5.5
- **数据库**: MySQL 8.0
- **缓存**: Redis 7
- **Java**: 17
