# 机器学习实验台

在二维画布上添加样本，逐步观察模型训练、分类、聚类和降维。访客可以直接实验，登录后可以保存进度，在个人中心恢复、修改或删除自己的实验。

| 学习方式 | 算法 |
| --- | --- |
| 有监督学习 | 一元线性回归、KNN、决策树、逻辑回归、SVM |
| 无监督学习 | K-means、DBSCAN、PCA |
| 半监督学习 | 标签传播 |

线性回归支持在拟合前调整学习率（0.01–0.50，默认 0.20）。点击「重新选点」可以保留样本并重置拟合进度，方便对比不同学习率。保存实验时会记录学习率，旧快照按原来的 0.20 恢复。

## 系统结构

```text
浏览器 → Nginx :8088（Vue 3 + TypeScript）
           └─ /api → Spring Boot :8080（Java 17）
                        ├─ HTTP → Flask :5001（Python 算法）
                        └─ JDBC → MySQL :3306（用户与实验）
```

- `frontend/src/algorithms.ts` 定义算法导航和指标，`App.vue` 负责页面切换，`api/` 管理请求和实验历史。
- [Java 后端](backend/src/main/java/com/mllearning/platform/experiment) 通过 `AccountSecurity` 处理身份认证，`AlgorithmClient` 调用计算服务，`ExperimentRepository` 读写实验。
- `ml-service/app.py` 校验输入并分发请求，`ml-service/algorithms/` 存放各算法的计算逻辑。Python 不直接连接数据库。

## 在本机部署整套平台

启动 Docker Desktop，在项目根目录首次配置环境变量。已有 `.env` 时请保留原文件。

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

编辑根目录的 `.env`，将 `ML_DB_PASSWORD` 设置为自己的非空密码。建议使用随机生成的长字母数字串，便于 Docker Compose 和本地 Spring Boot 一致读取。复用已有数据卷时请填写原密码，修改此文件不会重置 MySQL 账号。请勿提交 `.env`。

配置完成后启动平台。

```powershell
docker compose up --build -d --wait
```

打开 [http://127.0.0.1:8088](http://127.0.0.1:8088)，在导航中选择算法。

## 账号与实验历史

**首次升级会把全部旧实验设为公开、只读。** 任何能访问平台的人都可以读取旧实验的样本、参数和结果。升级前请确认旧数据适合公开并备份数据库。全新安装的公开区初始为空。

访客可运行全部算法并打开「公开区」里的实验。点击「登录后保存实验」可登录或注册，画布和当前步数会保留。登录后点击「保存实验」或「保存个人副本」，平台会创建一条个人记录，原来的公开实验仍可供其他人使用。退出时页面会清空本地实验状态，请提前保存进度。

用户名使用 3–32 位英文字母、数字或下划线，大小写通用。密码需要 12–64 个字符，UTF-8 编码最多 72 字节。Spring Security 使用 BCrypt 保存密码哈希，登录状态由服务器会话维护。会话空闲 30 分钟或后端重启后需要重新登录。使用 HTTPS 对外部署时，在 Compose 环境中设置 `ML_COOKIE_SECURE=true`，并配置独立的数据库密码。

浏览器从 `GET /api/auth/session` 获取当前用户名和 CSRF 令牌。注册、登录、退出、保存实验都需要在请求头里携带 `X-CSRF-TOKEN`，登录后重新读取令牌。各模块的历史接口默认读取公开区，`?scope=mine` 读取当前账号的个人记录。Spring Boot 从登录会话确定记录归属，读取详情时同时检查算法和可见性。

### 在个人中心管理实验

登录后打开[我的实验](http://127.0.0.1:8088/#profile)，可从表头切换九种算法。每页显示 10 条本人记录，按编号倒序排列。点击「修改」会把样本、参数和进度恢复到对应画布。如果目标画布有未保存的进度，可以取消覆盖。继续运行后，「保存修改」会更新原记录并保留原编号和创建时间。「另存为新实验」会生成独立副本。

点击「删除」后，在该行点击「确认删除」会永久删除记录。已打开的画布保留，可以再次保存为新记录。公开实验只读。

个人中心通过 `GET /api/me/experiments/{algorithm}?page=1` 分页，通过 `DELETE /api/me/experiments/{algorithm}/{id}` 删除。更新沿用各算法的保存请求体，在保存地址后追加 `/{id}` 并使用 PUT。一元线性回归的更新地址为 `/api/experiments/{id}`。写操作需要登录和 CSRF 令牌。

## 算法操作

一元线性回归从画布上的两个或更多样本开始。每次迭代通过梯度下降更新斜率和截距，对比拟合直线和均方误差的变化。

K-means 可以选 2 到 6 个簇。先放置足够的样本点，再在画布上放置同样数量的初始中心。每次「迭代一步」都会按最近的中心分组，并把中心移到组内样本的平均位置。

KNN 默认使用 3 类，可以选择 2–6 类。先放至少两个类别的样本，再添加待分类点和设置邻居数 K。点击「开始分类」后，悬停待分类点可预览类别，点击某点后才显示它的邻居连线和票数。票数并列时，在并列类别中取离待分类点最近的邻居所属的类别。

决策树分类使用 A、B 两类样本。每次点击「分裂一步」，算法会在一个区域画出一条横线或竖线，右侧显示切分前后的基尼不纯度。点击区域可以查看样本数和多数类别。保存后可以从已完成的切分继续。

逻辑回归分类使用 A、B 两类样本。每次点击「训练一步」，算法会用全部样本做一次梯度下降。画布显示 B 类概率等于 50% 的分类边界，右侧显示训练前后的交叉熵损失。训练后可点击任意位置查看 B 类概率，也可以保存实验后继续训练。

[SVM 支持向量机](http://127.0.0.1:8088/#svm) 演示线性软间隔二分类。把 A 类点放在左侧、B 类点放在右侧，在中间混入少量异类点。设置惩罚参数 C 后点击「训练一步」，观察分类边界、间隔线和优化目标值。点「返回选点」可以保留样本、调整 C 后重新训练。

[DBSCAN 密度聚类](http://127.0.0.1:8088/#dbscan) 每点一次「聚类一步」就检查一个样本。先放两团密集的点和几个孤立点，再设置邻域半径 ε 和最少点数 MinPts（包括点本身）。悬停预览邻域，点击查看邻域点编号。暂时标为噪声的点也可能随后成为某个簇的边界点。

[PCA 主成分分析](http://127.0.0.1:8088/#pca) 可以用沿斜线分布的样本试验。连续点击三次「分析一步」，依次查看均值与协方差、两个主轴、二维到一维的投影。点击样本查看它在第一主轴上的一维坐标。

标签传播默认使用 2 类，可以选择 2–6 类。先放置灰色样本，每类至少标一个点，同时保留至少一个灰点。每次「传播一步」，灰点根据最近的 K 个邻居在上一轮的各类分数更新，手动标记的点保持固定。开始传播后，悬停可预览点的标签，点击某点后才显示它的各类分数和邻居。恢复实验后可以从已保存的轮次继续传播。

## 服务与运维

| 服务 | 用途 |
| --- | --- |
| `web` | Nginx 提供打包好的 Vue 页面，并转发 `/api/` 请求 |
| `backend` | Spring Boot 提供 API，调用 Python 并读写 MySQL |
| `ml-service` | Flask 通过 Gunicorn 提供各算法的分步计算接口 |
| `mysql` | 保存实验数据，文件位于 Compose 的命名卷 |

可以用下面的命令查看运行状态和后端日志。

```powershell
docker compose ps
docker compose logs backend
```

停止整套平台可用 `docker compose stop`，之后用 `docker compose start --wait` 恢复。应用更新时重新执行构建启动命令，实验仍保存在 `ml-lab_mysql_data` 数据卷里。

验收新版时可以在平台正在运行的情况下直接执行 `docker compose up --build -d --wait`。Compose 会换掉有变更的容器，完成后刷新浏览器即可。

## 日常开发

单独启动开发数据库时，运行 `docker compose -f compose.db.yaml up -d --wait`。然后分别启动 IDEA 中的 Spring Boot、`ml-service/` 下的 Flask 和 `frontend/` 下的 Vite。

DBeaver 的 `127.0.0.1:3307` 连接的是开发库。整套部署的 DBeaver 地址是 `127.0.0.1:3308`，数据库名和默认用户名均为 `ml_lab`。两个库使用独立数据卷。Spring Boot 从项目根目录或 `backend/` 启动时会读取根目录的 `.env`，其他工作目录请显式设置环境变量 `ML_DB_PASSWORD`。

Spring Boot 启动时由 Flyway 应用数据库迁移。`experiments` 表的 `algorithm` 区分实验类型，`metric_value` 保存当前算法的摘要指标，`snapshot` 保存各算法自己的实验状态。上一版的回归记录会标为 `linear-regression`。

## Java 算法模块命名

入口类使用算法名，例如 `LinearRegression`、`KMeans`。算法专用的数据类用「算法名 + 用途」命名，统一使用 `StepRequest`、`StepResult`、`Snapshot`、`Summary` 和 `SavedExperiment` 作为后缀。供多个算法共用的类型按职责命名，例如 `ExperimentPoint`、`AlgorithmClient` 和 `ExperimentRepository`。


## 本地验证

前端使用 Node.js 22.19 或兼容版本。后端使用 JDK 17 和 Maven 运行 JUnit 测试，覆盖学习率校验和快照兼容性。算法测试使用 Python 3.12 和 Flask 测试客户端。这些测试无需启动数据库。

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build
mvn -f backend/pom.xml test

Set-Location ml-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
Set-Location ..
```
