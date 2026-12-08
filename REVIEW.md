# 修改前审查（目标 Shiroha/Folia 26.3）

## 1.2.2 展示修订修改前检查

- must_fix：品质页显示→UltimateShop旧Lore→PlaceholderAPI请求。原生计数只按单品质，不能用它冒充同酒十档合计；新增只读占位符读取十条既有缓存。请求必须先核实玩家所属Entity上下文；异步调用返回不可用标记，不跨区读玩家或库存。只返回字符串/不可变Usage，不持有Player，规则2/6/8。
- must_fix：主类onEnable注册扩展→onDisable关闭并unregister。无任务/线程池/HTTP/新缓存，旧请求用active开关终止；PAPI缺失时用现有中文消息停用桥接。规则1/8。
- defer：54格品质页和45格目录仅调整YAML布局；十档A～J、商店ID、价格及5/10/20成交限制均保留，不改数据库。
- 展示名称星级直接按已核实BreweryX BrewLore.updateQualityStars规则生成配置：每两品质1星⭑，奇数补半星⭒，颜色同getQualityColor。无需修改BreweryX或真实玩家酒品。

开发者 xWtree，组织 https://github.com/CloudXmc 。

1. must_fix：UltimateShop 菜单/卖出命令 → 产品识别 → BreweryItemHook。玩家物品在玩家 Entity 上下文读取；只传递本次 ItemStack，不缓存。补充 alcohol<0 拒绝，生成图标同样拒绝。规则6/8。
2. must_fix：UltimateShop SellProductMethod → ItemPreTransactionEvent → 本桥接限额管理器。交易在玩家所属 Entity 上下文；十档成交缓存由 UltimateShop 自己维护、异步保存。桥接每次至多读取十条计数、refreshTimes 后求和，不自建数据库、不扣物品/发钱。没有跨 Region 传递活对象。规则2/6/8。
3. must_fix：事件中嵌套发起同一玩家交易可在原成交计数增加前重复检查。ConcurrentHashMap UUID→令牌在预事件占用，完成事件释放；取消/异常在下一 Entity tick 释放，实体退休回调也释放；disable 清空并取消任务。只有UUID/令牌跨清理边界。规则1/2/7/8。
4. must_fix：当前 UltimateShop freeVersion=true，不初始化原生 shared_use_times。本实现不启用付费功能；只聚合免费版已有十条普通计数。每档保留原生5/10/20限制作为第二道校验。
5. defer：CoreProtect 无法原生跟踪 BreweryX 虚拟桶库存；本次回收桥接不伪造物理箱子交易，不处理酒桶回滚。
6. uncertain：其他插件强行反取消事件、绕过 UltimateShop 扣物品，或交易中途强杀导致前置未刷盘，超出本桥接事务保证；沿用商店持久化契约，必须正常停服。

未使用 getOwner() / 方块 getState()；未监听用户列出的五种需核验事件。依赖 API 只放 lib，全部为 compileOnly，不打入成品。

# 修改后三轮审查

1. 功能与范围：保留插件名、主类、公开钩子、三项配置键；版本升为1.2.1。新增监听只约束酒回收商品，所有库存与经济仍由UltimateShop负责。解酒双向拒绝，旧消息文件由默认资源补齐缺少的键。
2. Folia与性能：一次启动检测，所有调度仅经 SchedulerUtil 官方API，实体延迟固定1tick；旧Bukkit调度只在包装器Paper分支。交易在玩家owner内读取至多10条缓存，无反射调度、同步等待、getOwner或方块实体复制。共享可变表为ConcurrentHashMap；令牌锁仅做本地非阻塞任务取消，没有跨Region等待。没有监听用户列出的五种需核验事件。
3. 生命周期：预交易令牌在完成事件、失败后下一tick、实体退休及disable释放；令牌仅保存取消入口，不持有玩家/库存。所有监听disable注销，钩子active=false后返回null；旧钩子没有公开注销API，故不支持热卸载后原地注册，需完整重启。桥接未引入HTTP客户端/线程池/新数据库。

此文是静态代码审查；运行验证是独立的runtime-result-1/2.json，不将加载声明当作线程安全证明。
第三方商店内部数据库崩溃一致性/跨服同步不是桥接新增事务保证；沿用目标本地修复版契约。测试不构成所有插件组合的普遍安全承诺。


## 1.2.4 最终展示修订三轮复核（Shiroha/Folia 26.3）

- 生命周期问题点：onEnable→扩展注册→失败时disable→close。注册与关闭均在插件生命周期上下文；只持有服务引用、版本字符串与布尔状态，不跨区携带玩家。按规则8，仅本实例register成功后允许unregister，避免启动失败时注销其他实例的扩展；归类must_fix。
- 功能与范围：目录45格、品质54格中央两排五档；1170个商品只改展示。酒名采用已核实的BreweryX⭑/⭒，Lore沿用现有UltimateShop语言；配置ID、商品键、交易额度与数据库格式保留。最终桥接版本1.2.4。
- Folia与性能：占位符入口先检查active与玩家owner，异步或错误上下文返回--。同种酒只读取至多十条原成交缓存，Usage为不可变快照；不新增调度、IO、阻塞、跨区访问或getOwner。所有延迟调度仍经原包装器且至少1tick。未引入列出的五种事件。
- 生命周期与资源：占位符扩展无任务、新缓存、线程池或客户端，不保存Player；disable先active=false再注销本实例扩展并清引用。原交易锁与钩子清理保持，需完整重启替换。
- 验证：runtime-result-1.json在1.2.3完成1525项检查（含真实Lore、1170档、54/45布局及原生星级）；1.2.4仅修注册归属清理，runtime-result-2.json完成重启计数、跨品质上限和停用扩展/钩子检查。均正常停服，业务错误为空。非真人客户端验收。
