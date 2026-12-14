# Changelog

## 0.7.1

### 更新日志（中文）

这次更新的重点是武器手感和镇上的两户人家。以下是相对上一正式版 **0.7.0** 的主要变化，包含未单独发布的 0.7.0fix1–fix4。

#### 武器特效重做

- 银河剑、银河匕首、无尽之刃、无尽匕首、熔岩武士刀、龙牙短刀、雪人牙、股骨、雕刻刀、森林剑、精灵之刃、圣剑、圣堂之刃、黑曜石之刃、骨化剑、黑暗剑、淬火阔剑、水晶匕首、蛇形邪剑、海王星大剑、矮人匕首、生锈的剑、钢制轻剑、木剑、海盗剑、镀银军刀、弯刀、铁刃、彩虹猫之刃、骨剑、双刃大剑、昆虫头部、钢刀、矮人剑、铁制短剑、疾风利剑、飞贼之胫和暗影匕首，共 38 把武器的挥砍、刀光、命中和技能表现重新制作。每把武器有自己的刀光和技能造型，配上立体碎屑、光效和音效。被冻住的生物保留本来的外观，只罩上一层冰蓝色。
- 重做还没有全部完成。其余武器会在后续版本陆续更新，已经重做的个别武器也可能继续调整。
- 农具、钓竿和弹弓的第一人称与第三人称动作重做，包括镰刀的挥动和收竿姿势。

#### 室内与小镇

- 莉亚小屋和海莉与艾米丽家按原版室内重新布置，家具、摆设和房间格局都对照原版摆放。
- 每种农场都有与原版对应的农舍外观。
- 镇上的剧情不论从哪个入口进镇都能触发。

#### 山谷里的生活

- 山谷里多了松鼠、负鼠、野蛙、岸蟹、蝴蝶、萤火虫和果蝠。绿雨天还会长出巨型蕨。
- 浣熊一家会按季节提出委托。完成委托会扩建浣熊商店，并解锁“热心邻居”成就。联机时，多名玩家可以一起完成第一个委托。
- 想离开当前的共享农场，可以去找刘易斯。农场主离开时，会把农场转交给其他成员。
- 新建农场和农夫档案界面按原版角色创建界面重做。
- 电影院的零食、观影反应和影片旁白随游戏语言显示。零食在电影开场后送到。

#### 修复

- 修复装有 Sodium 0.8.14 时启动即崩溃、与第一人称模型模组同用时手持工具栈溢出，以及配偶农舍没有门时服务器崩溃。
- 蝙蝠、闹鬼骷髅、苍蝇和熔岩精灵按原版方式追击，不再贴身连打。
- 主农舍和联机小屋的门会确认落点有地板。切换存档或重开服务器时，节日、村民和玩家的临时状态不再带到下一个世界。
- 炸弹炸开的树枝会给木头；赌场楼梯可以走回绿洲；同一种晶洞的产出不再雷同；送货委托只来自已经认识、当时也在场的村民；森林树桩会清掉整片占地；旧下水道恢复双向通行；草原农场的起始小鸡会吃饲槽里的干草；风暴天气在登出和联机后保持不变；书商的交易台只在他来访的日子、在摊位前开放。
- 木桶要陈酿到铱星品质才出货，中途敲下来仍保留当时的品质。树液采集器的成品气泡对附近所有玩家及时显示。
- 温室里空着的耕地可以用镐恢复成泥土，再重新施肥。肥料施不上时会说明原因，保湿土壤会提示第二天保持湿润的概率。
- JEI 图鉴恢复十种语言的翻译；武器提示框里的图标恢复颜色。仅供开发的调试指令不再出现在玩家服务器上。
- 性能：空闲的告示牌不再每刻更新，寻路改为分页搜索，装饰方块的碰撞形状合并后缓存。

**版本与存档。** 更新前请备份完整世界目录。网络协议已更新，客户端和服务端都需要 0.7.1。Minecraft 1.20.1 使用 Forge，1.21.1 使用 NeoForge 或实验性 Fabric；Fabric 另需 Fabric API 和 Forge Config API Port。1.21.1 世界不支持直接降级到 1.20.1。

### Update Log (English)

This update is about how the weapons feel in hand and two households in town. The changes below are relative to the previous official release, **0.7.0**, and include the unpublished 0.7.0fix1–fix4.

#### Weapon effects

- Swings, trails, hits and skills were redone for 38 weapons: the Galaxy Sword and Dagger, Infinity Blade and Dagger, Lava Katana, Dragontooth Shiv, Yeti Tooth, Femur, Carving Knife, Forest Sword, Elf Blade, Holy Blade, Templar's Blade, Obsidian Edge, Ossified Blade, Dark Sword, Tempered Broadsword, Crystal Dagger, Wicked Kris, Neptune's Glaive, Dwarf Dagger, Rusty Sword, Steel Smallsword, Wooden Blade, Pirate's Sword, Silver Saber, Cutlass, Iron Edge, Meowmere, Bone Sword, Claymore, Insect Head, Steel Falchion, Dwarf Sword, Iron Dirk, Wind Spire, Burglar's Shank and Shadow Dagger. Each has its own trail and skill shape, with 3D debris, light and sound. Frozen creatures keep their own look under an ice-blue tint.
- The rework is not finished. The remaining weapons follow in later versions, and some reworked ones may still change.
- First- and third-person motions for farm tools, fishing rods and the slingshot were redone, including the scythe swing and reeling poses.

#### Interiors and town

- Leah's Cottage and Haley and Emily's house are refurnished after the original interiors, with furniture, decorations and room layouts placed as in the original.
- Every farm type has its own farmhouse exterior after the original.
- Town events start whichever entrance you use to reach town.

#### Life in the valley

- Squirrels, opossums, wild frogs, shore crabs, butterflies, fireflies and fruit bats now live in the valley. Green rain grows giant ferns.
- The raccoon family brings seasonal requests. Completing them expands the raccoon shop and unlocks the Good Neighbors achievement. In multiplayer, several players can share the first request.
- To leave a shared farm, talk to Lewis. An owner who leaves hands the farm to another member.
- The new farm and farmer profile screens follow the original character creation screen.
- Movie theater snacks, reactions and film narration follow the game language. Snacks arrive after the film starts.

#### Fixes

- Fixed a startup crash with Sodium 0.8.14, a stack overflow when holding tools with first-person model mods, and a server crash when a spouse's farmhouse has no door.
- Bats, haunted skulls, flies and magma sprites chase as in the original instead of sticking to the farmer.
- Farmhouse and cabin doors check for floor at the destination. Festival, villager and player state no longer carries over when you switch saves or restart a server.
- Blasted twigs drop wood; the casino stairs lead back to the oasis; cracking the same kind of geode gives varied treasure; delivery requests only come from villagers you have met who are around; forest stumps clear their whole footprint; the old sewer routes work both ways; Meadowlands starter chickens eat hay from their troughs; windstorms survive logging out and multiplayer; the bookseller's trade desk opens only at his stall on a visiting day.
- Casks pay out only at iridium quality, and knocking one loose early keeps its current quality. Tapper product bubbles show up for every nearby player.
- Empty greenhouse beds can be turned back into dirt with a pickaxe and fertilized again. Fertilizer explains why it cannot be applied, and retaining soil states the chance it stays watered overnight.
- JEI archive translations are restored in ten languages, and weapon tooltip icons are back in colour. Development-only debug commands no longer appear on player servers.
- Performance: idle signs no longer tick, pathfinding searches in pages, and decor collision shapes are merged and cached.

**Versions and saves.** Back up the entire world directory before updating. The network protocol changed, so clients and servers both need 0.7.1. Use Forge for Minecraft 1.20.1, or NeoForge or experimental Fabric for 1.21.1. Fabric also requires Fabric API and Forge Config API Port. Directly downgrading a 1.21.1 world to 1.20.1 is unsupported.

## 0.7.0fix4

- 武器技能特效大幅重做：银河剑、银河匕首、无尽之刃、无尽匕首、熔岩武士刀、龙牙短刀、雪人牙、股骨和雕刻刀等武器的挥砍、刀光、命中和技能表现重新制作。被冻住的生物保留原本的外观，只罩上一层冰蓝色。
- Reworked weapon skill effects: swings, trails, hits and skills for the Galaxy Sword and Dagger, Infinity Blade and Dagger, Lava Katana, Dragontooth Shiv, Yeti Tooth, Femur, Carving Knife and others. Frozen creatures keep their own look under an ice-blue tint.
- 农具、钓竿和弹弓的第一人称与第三人称动作重做，包括镰刀挥动和收竿姿势。
- Redid first- and third-person motions for farm tools, fishing rods and the slingshot, including the scythe swing and reeling poses.
- 每种农场都有对应原版的农舍外观；联机农场帮手的床位与加入流程已调整。
- Every farm type has its own farmhouse exterior after the original, and the farmhand bed and join flow was adjusted.
- 可以通过刘易斯离开当前的共享农场。农场留给其他成员；农场主离开时把农场转交给其他成员。
- Farmers can leave a shared farm through Lewis. The farm stays with the other members; an owner who leaves hands it over.
- 姜岛火山通道、威利的邀请和度假村访客修复；宠物领养、婚后家庭、婚礼队伍和居民地图相关修正。
- Fixes for Ginger Island volcano passages, Willy's invitation and resort visitors, plus pet adoption, married households, the wedding procession and the resident map.
- 镇上的剧情在玩家从任何入口进入小镇时都能触发，不再只认森林那条路。
- Town events now start however the player enters Town, not only along the forest road.
- 修复配偶的农舍没有门时，配偶通勤导致服务器崩溃的问题。
- Fixed a server crash when a spouse commuted to a farmhouse that had no door.
- 在同一个客户端里切换存档或重开服务器时，节日、NPC 和玩家临时状态不再带到下一个世界；玩家登出时统一清理该玩家的临时记录。
- Festival, NPC and per-player session state no longer carries over when switching saves or restarting a server in the same game; a player's session records are cleared together on logout.
- 性能：空闲的告示牌不再每刻更新，寻路分页搜索，装饰方块的碰撞形状合并缓存。
- Performance: idle signs stop ticking, pathfinding searches in pages, and decor collision shapes are merged and cached.

## 0.7.0fix3

- 修复装有 Sodium 0.8.14 时游戏启动即崩溃的问题。今后 Sodium 的光照接口对不上时，只关闭方块上的戒指光照，游戏照常启动。
- Fixed a startup crash with Sodium 0.8.14. If a future Sodium changes its lighting interface, only ring light on terrain is disabled and the game still starts.
- 蝙蝠、闹鬼骷髅、苍蝇和熔岩精灵按原版方式追击：撞到农夫后会冲过去再绕回来，不再贴在身上每秒多打一下。
- Bats, Haunted Skulls, Flies and Magma Sprites now chase as in the original: after hitting the farmer they fly through and circle back instead of clinging and striking every second.
- 镜头离玩家较远的剧情（如莱纳斯的帐篷剧情）会先加载镜头所在区域，不再拍到缺失的地形或星空。
- Cutscenes filmed far from the player, such as Linus's tent event, now load the filmed area first instead of showing missing terrain.
- 海莉的奶牛照片改在玛妮谷仓的牛栏里拍摄，构图与原版一致。
- Haley's cow photos are now taken in the stalls of Marnie's barn, framed as in the original.
- 新建农场和农夫档案界面按原版角色创建界面重做，裤子颜色会随存档保存。
- Redid the new-farm and farmer profile forms after the original character creation screen. The chosen pants colour is saved.
- JEI 图鉴新增“地点”页，按季节列出各地的野生采集物和远古斑点产出。
- The JEI archive adds a Places page listing each location's seasonal forage and artifact spot finds.
- 修复与第一人称模型模组同时使用时手持工具导致的栈溢出。
- Fixed a stack overflow when holding tools alongside the First-person Model mod.
- 武器 tooltip 中的属性和技能图标恢复原有颜色，不再显示成黑色剪影。
- Weapon tooltip stat and skill icons keep their colours again instead of showing as black silhouettes.
- 制作页配方提示的标题改回“原料”，原料图标与对应行对齐。
- The crafting page recipe tooltip heading reads "原料" again in Chinese, and each ingredient icon sits on its own line.
- 恢复 JEI 图鉴在德、西、法、匈、意、日、韩、葡、俄、土十种语言中的翻译，并补全“地点”页文字。
- Restored the JEI archive translations in German, Spanish, French, Hungarian, Italian, Japanese, Korean, Portuguese, Russian and Turkish, including the new Places page.

## 0.7.0fix2

- 优化了法师塔等场景的屋顶模板碰撞计算，避免区块加载时重复构建碰撞形状。
- Reduced lag when loading roof templates, including the Wizard's Tower, by eliminating redundant collision work.
- 公告板委托的兑奖券会优先放进背包。背包满时，兑奖券仍掉在脚边，掉落时不再显示拾取提示。
- Help Wanted prize tickets go into the backpack first. If the backpack is full, the ticket drops at the player's feet without a pickup notification.
- 可以在鹈鹕镇室外放置和使用普通储物箱，即使公共区域建造权限关闭。玩家可以收回自己放下的箱子。
- Ordinary storage chests can be placed and used outdoors in Pelican Town while public building is disabled. Players can remove chests they placed.

## 0.7.0fix1

- 主农舍和联机小屋的门现在确认目标落点有地板。传送失败或漏触发时，服务器将玩家留在安全地面。
- Farmhouse and multiplayer cabin doors now verify a usable landing and return players to safe ground when a crossing fails or is missed.
- Fabric 开发构建已恢复。已核对并更新 Mixin 插件覆盖的上游指纹。
- Restored the Fabric development build by reviewing and updating the Mixin plugin override fingerprint.

## 0.7.0

### 更新日志（中文）

这是《星野牧歌》迄今规模最大的一次更新。以下是相对上一正式版 **0.6.3fix2** 的主要变化。

#### 姜岛

- 收到威利的来信后，可以去鱼店后面的船坞交付修船材料。修复完成就能买票出海。同一农场的成员合力修同一艘船、经营同一座岛；不同农场分别保存自己的修复和建设进度。
- 金核桃有了更多来处和去处。沿途留意土里的挖掘点、垂钓收获和鹦鹉的提示，用找到的核桃修复断桥、农舍、度假村和鹦鹉快递。西部农场可以种植、住宿和出货。度假村开放后，镇民会乘船来访，格斯也会到海边吧台营业。
- 岛上各处有了值得专程跑一趟的事。去化石挖掘场和岛屿办事处捐赠标本、回答调查，替贝啼一路交换纪念品，按美食家青蛙的描述种出作物，或去寻找宝石鸟、音乐水晶和雨天的美人鱼。雷欧的故事也从丛林树屋延伸到山谷。
- 火山地牢加入每日变化的房间、水壶冷却熔岩、机关门、怪物、宝箱和中途商店。从山脚一路探索到火山口后，可以打开返程捷径。收集足够金核桃还能进入齐先生的核桃房，使用齐钻商店并查看完美度进展。

#### 村民、恋爱与婚后生活

- 村民有了更多会在特定地点、天气或好感阶段发生的故事。可以去图书馆听艾利欧特朗读，陪莉亚筹办画展，参加艾米丽的服装疗法，或一路跟着山姆从组乐队走到为节目作曲。事件中补上了角色动作、道具、走位及后续来信；剧情事件文件由 59 份增至 231 份。
- 从花束、雨天去海边找老水手买美人鱼吊坠，到求婚、婚礼和礼成回家，关系会延续到婚后的住处。联机农夫也能用结婚戒指向另一位玩家求婚。科罗布斯有自己的室友生活和海边剧情。
- 十二位可结婚村民各有自己的配偶房。婚后可以在厨房、门廊或专属庭院遇见伴侣；他们会外出探亲、帮忙浇水、喂动物或修篱笆。家庭生活还包括生育或领养、取名、孩子从婴儿到学步，以及在节日里与家人相遇。

#### 节日与夜市

- 重做了复活节寻蛋赛和花舞节的舞伴站位。联机寻蛋时，每个藏点只给先找到它的农夫计分。夏威夷宴会重新安排了农夫在汤锅旁的位置，月光水母之舞重做了水母群靠岸时的游动与发光。
- 秋季展览会可以布置农产品展台、挑战弹弓靶场；万灵节迷宫有宝箱和捷径。冬天可以参加冰钓比赛、寻找冬日星盛宴的赠礼对象。鱿鱼节和鳟鱼大赛也有现场摊位与奖励。
- 夜市重做了船体、舱门和潜艇航程。逛完画摊、看过美人鱼演出，可以穿过舱门下潜，抵达海底后再抛竿。沙漠节补上摊位互动、仙人掌礼物和艾米丽的换装搭配。

#### 农场、动物与家具

- 罗宾的柜台可以办理主农舍升级、翻修和联机小屋改款。新增七款小屋外观，不同升级阶段对应各自的房屋布局。助手有自己的门牌、住处和婚后房间，节日结束会回自己家的门廊。
- 重做畜棚和鸡舍居民的进食、出门、归巢与次日生产。鸭子能下水，兔子会跳跃并随成长改变外形；孵化、幼畜命名、自动抚摸和收集产物都按所属畜舍结算。升级或搬迁畜舍时，动物和室内未收取的产物会随住处迁移。
- 山谷里多了野兔和成群觅食的小鸟，海边能遇到海鸥，树林里能看到啄木鸟，入夜还有猫头鹰飞过。猪拱出的松露偶尔会自己跑起来——那是一只伪装的松露蟹。
- 家具目录和罗宾的货架里有了更多能实际布置的床、桌椅、衣柜、壁炉和灯具。农舍可分房间更换墙纸，配偶房则保留各人的习惯：例如塞巴斯蒂安房里的青蛙生态箱、玛鲁的仪器和艾利欧特的书房。
- 解散已经盖过房的农场后，新农户会分到另一块地，旧地窖和家具不会挡住新房施工。Forge 1.20.1 上，佩妮重新布置卧室时也能正确收起空置的双格机器，正在加工的机器会留在原位。
- Fabric 1.21.1 上，区块保存时也会写入饲槽和自动收集器的结算记录。重新加载后，配偶添过的饲料会从筒仓正确扣除。

#### 缝纫与染色

- 收到艾米丽的邀请后，可以到她家使用缝纫机。配方表收录 322 条搭配：同一匹布换一种线轴材料，就可能从上衣变成裤子或帽子。比如用秋天在河里钓到的鲑鱼，可以做出褪色牛仔上衣。
- 可染衣物可以用材料上色，也可以到染缸调色。衣物收进衣柜再取出仍保留染色；穿上后，上衣和裤装会跟随角色站立、行走与屈膝。绿洲商店也有每日轮换的上衣和常备裤装。

#### 社区中心、Joja 与电影院

- 献祭后能看到房间逐步修复，锅炉、鱼缸、公告栏和金库都有各自的现场交互；错过领取的献祭奖励可以找回。选择 Joja 的农场会走仓库改建和社区工程路线。
- 电影院从售票窗口一直做到散场。可以买票邀请村民，按对方喜好挑零食，入座观看轮映的八部影片，也可以在大厅试试抓娃娃机。同一部电影，带不同的人来看，会听到不同的反应。

#### 山谷里的其他变化

- 在星露谷从 9 格背包起步。皮埃尔柜台的三次扩容分别花费 2,000、5,000、10,000 金，每次多一排，最多 36 格。旧存档封存格里的物品会暂存并尝试送回个人箱子。
- 夏季绿雨会改变山谷的天色和植被，野外会长出特殊的树和杂草。森林里的巨型树桩可以修复，之后能遇见浣熊一家，陆续接到他们的请求。
- 危险矿井和骷髅洞穴入侵有各自的怪物、矿石和挑战进度。核桃房的特别任务还包括齐瓜、限时料理和传说鱼家族。采石场矿井也有了自己的地形与漂浮头骨。
- 马厩里的马可以取名、喂胡萝卜，也能用马笛召回。农场迈入第三年时，爷爷会按经营、技能和人际关系等进展点亮神龛的蜡烛；之后可以带钻石回来，请他重新评价。

**版本与存档。** 更新前请备份完整世界目录。Minecraft 1.20.1 使用 Forge，1.21.1 使用 NeoForge 或实验性 Fabric；Fabric 另需 Fabric API 和 Forge Config API Port。1.21.1 世界不支持直接降级到 1.20.1。Forge 1.20.1 延续两项既有差异：不提供 FLOW / BOLT 纹饰，也不支持鱼塘水通过滴水石灌注炼药锅。

### Update Log (English)

From the boat behind Willy’s shop to the walk home after a wedding, 0.7.0 expands both island exploration and everyday life in the valley. This is Starfield Pastoral’s largest update to date. The changes below are relative to the previous official release, **0.6.3fix2**.

#### Ginger Island

- Willy’s letter leads to the dock behind his shop. Deliver the repair materials, then buy a ticket once the boat is ready. Farmhands on the same farm repair one boat and share one island. Each farm saves its own construction progress.
- Dig, fish and follow the parrots’ hints for Golden Walnuts. Spend them on the bridge, farmhouse, resort and Parrot Express. Grow crops, stay overnight and ship produce on the western farm. Once the resort opens, villagers can come for the day and Gus can tend the beach bar.
- Donate fossils and answer surveys at the Island Field Office, follow Birdie’s keepsake trade, grow the crops described by the Gourmand Frog, and seek out the gem birds, musical crystals and rainy-day mermaid. Leo’s story now leads from his jungle treehouse to the valley.
- The Volcano Dungeon has daily room layouts, lava you can cool with a watering can, gated passages, monsters, treasure and a midway shop. Reach the caldera to open a shortcut back. Collect enough walnuts to enter Qi’s Walnut Room, spend Qi Gems and check perfection progress.

#### Villagers, courtship and family

- Place, weather and friendship now bring more stories into the valley. Attend Elliott’s library reading, help Leah put on an art show, join Emily’s clothing therapy session, or follow Sam from band practice to composing for television. Scenes gained character movement, props and follow-up letters. The event collection grew from 59 files to 231.
- Give a bouquet, seek out the Old Mariner on a rainy day for a Mermaid’s Pendant, and return home together after the wedding. In multiplayer, a farmer can propose to another player with a Wedding Ring. Krobus has a roommate routine and a story by the sea.
- All twelve marriage candidates have individual spouse rooms. Spouses spend time in the kitchen, on the porch and on their patios, visit family, and can water crops, feed animals or mend fences. Families can welcome a child by birth or adoption, choose a name, see the child grow into a toddler and meet up at festivals.

#### Festivals and the Night Market

- The Egg Hunt now credits each hiding spot to the first farmer to reach it in multiplayer. Dance partners take their places in the reworked Flower Dance. Farmers have new places by the Luau soup pot, and a newly animated shoal lights up the water as the Moonlight Jellies approach the shore.
- Arrange a Grange Display and try the slingshot range at the Fair. Look for the chest and shortcut in the Spirit’s Eve maze, enter the winter ice-fishing contest and meet your secret gift recipient at the Feast of the Winter Star. SquidFest and the Trout Derby have booths and rewards.
- The Night Market has rebuilt boats, cabin entrances and a reworked submarine voyage. After visiting the painter or watching the mermaid show, step through the hatch and wait for the submarine to reach the seabed before casting. The Desert Festival adds stall interactions, a cactus gift and outfits picked by Emily.

#### Farmhouses, livestock and furniture

- Visit Robin to upgrade or renovate the farmhouse and restyle a multiplayer cabin. Seven cabin exteriors have layouts for their upgrade stages. Farmhands get their own address and spouse room, and return to their own porch after a festival.
- Coop and barn animals now follow revised feeding, outdoor, bedtime and morning production routines. Ducks can swim and rabbits hop and change appearance as they grow. Hatching, naming newborns, auto-petting and collecting produce follow the animal’s assigned home. Moving or upgrading a building carries its residents and uncollected indoor produce with it.
- Watch for wild rabbits and flocks of ground birds, gulls along the coast, woodpeckers in the trees and owls in flight at night. Occasionally a truffle your pig digs up will scuttle away on its own. That’s a disguised Truffle Crab.
- The Furniture Catalogue and Robin’s shop offer more beds, tables, chairs, wardrobes, fireplaces and lights. Decorate farmhouse rooms with separate wallpaper, or furnish around a spouse’s own belongings, including Sebastian’s frog terrarium, Maru’s instruments and Elliott’s study.
- New farmers receive a different plot when a retired farm already had a house. Old cellars and furniture no longer block construction. On Forge 1.20.1, Penny can pack up an empty two-block machine when redecorating the bedroom and leaves working machines in place.
- On Fabric 1.21.1, chunk saves preserve feeding and collection records. When the chunk reloads, feed provided by a spouse is correctly deducted from the silo.

#### Tailoring and dyeing

- Emily’s invitation gives you access to her sewing machine. The catalogue contains 322 recipes, with the spool ingredient deciding whether a piece of cloth becomes a shirt, trousers or a hat. A salmon caught in the river in autumn, for example, makes a Faded Denim Shirt.
- Use ingredients or the dye pots to colour dyeable garments. Clothes keep their colour in storage and follow the farmer’s pose when worn. The Oasis stocks a rotating daily shirt and a permanent selection of bottoms.

#### Community Center, Joja and the cinema

- See rooms change as bundles are completed, interact with the boiler, fish tank, bulletin board and vault, and recover missed bundle rewards. Farms that choose Joja take the warehouse and community development route.
- Buy a cinema ticket, invite a villager, pick out a concession and take your seats. Eight films rotate through the theatre, guests react according to their tastes, and the lobby has a crane game.

#### Elsewhere in the valley

- Start with nine backpack slots in Stardew dimensions. Pierre sells three extra rows for 2,000g, 5,000g and 10,000g, bringing capacity to 36. Items in newly locked slots on an older save are held for delivery to your personal chest.
- Summer Green Rain changes the sky and brings unusual trees and weeds to the valley. Repair the Giant Stump in the forest to meet the raccoons and start fulfilling their requests.
- The Dangerous Mines and Skull Cavern Invasion have distinct enemies, mining nodes and challenge progress. Walnut Room requests also include Qi’s Crop, Qi’s Cuisine and Extended Family. The Quarry Mine has its own terrain and Haunted Skulls.
- Name your horse, offer it a carrot or call it with a Horse Flute. As the farm enters its third year, Grandpa’s evaluation lights candles at his shrine according to progress in farming, skills and friendships. Bring a diamond to ask for another evaluation.

**Versions and saves.** Back up the entire world directory before updating. Use Forge for Minecraft 1.20.1, or NeoForge or experimental Fabric for 1.21.1. Fabric also requires Fabric API and Forge Config API Port. Directly downgrading a 1.21.1 world to 1.20.1 is unsupported. Forge 1.20.1 retains its existing exceptions for the FLOW and BOLT armour trims and Fish Pond Water filling a cauldron through dripstone.

## 0.6.3fix2 - 2026-10-23

### 更新日志（中文）

- 修复沉浸式门的光影管线、深度合成及渲染状态恢复，改善门内空白、聊天字体污染和透明地形显示；不同光影的水面反射、折射仍需逐组合验证，不宣称全部光影兼容。
- 优化机器产物气泡的批量绘制及静态模型光照缓存，减少重复提交，保留原生物品渲染和遮挡关系。
- 修复木乃伊被炸弹终结时的状态处理，更新沙漠节巴士和 Joja 会员交互。
- 更新姜岛船只放置、场景道具与植物碰撞，补充棕榈建筑方块；旧整棵棕榈模型仅保留存档迁移，迁移不覆盖玩家替换的方块。
- Forge 1.20.1 同步共同内容，保留平台专属适配、Apothic Attributes 兼容及社区中心槽位递归修复；继续保留既有 FLOW / BOLT 和鱼塘水滴水石功能差异。
- 新增 Fabric 1.21.1 实验性安装包，与 NeoForge 共用主线内容和资源，并加入独立的构建、平台测试、Mixin 及生产专服保存重开验证。Fabric 客户端画面、GUI 和可选渲染模组组合仍需实机验收。

三个加载器的安装包不可混装。Fabric 需要 Fabric API 和 Forge Config API Port，详见 `fabric/INSTALL.md`。

### Update Log (English)

- Repairs portal shader pipelines, depth compositing and render-state restoration, addressing empty portal views, corrupted chat text and translucent terrain. Water reflections/refraction still require verification per shader combination; universal shader support is not claimed.
- Batches machine product bubbles and caches static-model lighting while retaining native item rendering and occlusion.
- Fixes terminal mummy/bomb state handling and updates Desert Festival bus and Joja membership interactions.
- Updates Ginger Island boat placement, props and plant collision. Adds palm building blocks and retires old whole-tree models through migration that preserves player replacements.
- Synchronizes Forge 1.20.1 while retaining its platform adaptations, Apothic Attributes compatibility and Community Center slot-recursion fix. Existing FLOW / BOLT and Fish Pond Water dripstone differences remain.
- Introduces an experimental Fabric 1.21.1 package sharing the mainline content/resources, with independent build, platform tests, Mixin audit and production server save/reopen checks. Client visuals, GUI and optional renderer combinations remain unverified.

Install only the package matching your loader. Fabric also requires Fabric API and Forge Config API Port; see `fabric/INSTALL.md`.

## 0.6.3fix1 - 2026-10-05

### 更新日志（中文）

**0.6.3fix1 · 稳定性、种植与交互修复**

两个安装包分别用于 Minecraft 1.20.1 / Forge 与 Minecraft 1.21.1 / NeoForge，不能混装。更新前请备份完整存档；不支持将 1.21.1 世界直接降级到 1.20.1。

#### 两个版本的共同内容

- 修复新世界生成停在 0%、后台地形任务跨线程交接调色板时卡住或报错的问题；修正模板屋顶在光照阶段触发邻近区块加载的问题。
- 修复温室部分格子无法种植双层作物、上半截覆盖相邻作物或障碍物的问题；旧温室只迁移占据种植空间的历史光源，保留作物、土壤、容器和玩家改造。
- 修复茶树种植日期与采收记录在保存重载后丢失，兼容旧坐标格式，并从现有生长阶段恢复遗漏的登记。
- 修复手持物品时 Shift 右键无法取回摆放的料理、饮品和鱼的问题；取回保留原物品的品质与其他数据，背包已满时只掉落一份。
- 修复自动收集器拆除后复活或重复掉落，以及建筑管理网络消息无法传递动物 UUID 的问题；迷你冰箱扩为原版的 36 格，保留旧库存的位置。
- 修复飞蛇、蝙蝠和苍蝇受击后追踪加速立即抵消击退的问题，保留怪物各自的击退、免疫和地面行动规则。
- 修正林冠下采集物刷新、未加载区域抵达后当日补刷及每日上限；采集物不再替换流体，补充森林春葱簇与海滩潮池刷新。
- 加入可保存的旧版生命／体力条选项；修正 HUD 数字绘制、机器产物气泡多层图标的前后顺序，以及原生动画在渲染时间回退时短暂重启的问题。
- 更新冈瑟的原生模型与待机、眨眼、行走和回望动作，修正短外套衣摆与髋部的连接；NPC 剧情动作缺少对应片段时保留同一角色的待机姿态并记录提示。
- 修正钓鱼经验、宝箱出现资格、逃鱼时的渔具磨损和高效附魔体力消耗；修正晶球统计、料理书配方范围、任务完成对话／邮件，以及特别订单解锁与击杀计数规则。
- 按原版修正战败物品丢失资格：普通武器、弹弓和靴子可丢失，农具、镰刀、戒指及原版明确保护的武器保留。
- 补充模组沙质台阶和楼梯及其合并、转角、含水与掉落行为；农场铺设地板／道路提供对应的临时移速加成。
- 完善姜岛道具的手持放置、支撑面、变体保留、碰撞和拆除；补充船只水面锚定与轻微摇晃、宝石台物品存取、巨龟场景角色及旧道具别名兼容。**姜岛整岛建造及全部原版玩法仍未完成。**

#### Forge 1.20.1

- 同步本次 1.21.1 的共同内容，保留 Forge 的 API、存档数据和资源格式适配；修复官方命名开发环境中的物品堆叠数量 Mixin 映射错误，补充开发／SRG 两种环境的实际验证，并改进服务器启动、保存与退出检查。
- 继续保留两项已确认差异：不包含 FLOW / BOLT 两套纹饰及模板；不移植鱼塘水经滴水石灌注炼药锅的功能。

### Update Log (English)

**0.6.3fix1 · Stability, Planting and Interaction Fixes**

Use the matching Minecraft 1.20.1 / Forge or Minecraft 1.21.1 / NeoForge package, not both. Back up the entire save before updating. Directly downgrading a 1.21.1 world to 1.20.1 is not supported.

#### Shared Content

- Fixes world creation stalling at 0% and palette handoff errors between terrain workers. Prevents template roofs from loading neighboring chunks during lighting.
- Fixes tall-crop planting failures and upper crop blocks overwriting adjacent crops or obstructions. Existing greenhouses relocate only historical lights occupying planting space, preserving crops, soil, containers and player changes.
- Fixes tea-bush planting dates and harvest records being lost after reload. Supports legacy coordinates and recovers missing registrations from saved growth stages.
- Fixes Shift-right-click retrieval of placed dishes, drinks and fish while holding an item. Retrieved servings retain quality and other item data; a full inventory drops exactly one serving.
- Fixes Auto-Grabbers reappearing or duplicating drops when dismantled, and animal UUIDs being rejected by building-management packets. Expands Mini-Fridges to the original 36 slots while preserving existing inventory positions.
- Fixes Serpents, Bats and Flies immediately canceling accepted knockback with chase acceleration, while retaining each monster's movement and immunity rules.
- Corrects forage spawning beneath forest canopies, current-day spawning when entering previously unloaded areas, and daily caps. Forage no longer replaces fluids; adds forest Spring Onion clusters and beach tide-pool spawning.
- Adds a persistent option for the legacy health and energy bars. Corrects HUD digit rendering, layered product-bubble icons, and native animations briefly restarting after render-time corrections.
- Updates Gunther's native model and idle, blink, walk and attention animations, with improved short-coat and hip connections. Missing NPC cutscene clips retain that character's idle pose and produce a diagnostic warning.
- Corrects fishing experience, treasure eligibility, tackle wear after an escape, and Efficient-enchantment stamina costs. Also corrects geode statistics, cooking-book recipe scope, quest dialogue/mail updates, and Special Order unlock and kill-count rules.
- Corrects defeat-related item-loss eligibility: ordinary weapons, slingshots and boots can be lost; farming tools, scythes, rings and explicitly protected weapons remain protected.
- Adds the mod's sand slabs and stairs with merging, corners, waterlogging and appropriate drops. Farm flooring and paths provide their corresponding temporary movement-speed bonus.
- Improves Ginger Island prop placement, support faces, variants, collision and removal. Adds surface-water boat anchoring and subtle motion, gem-pedestal item storage, the giant-turtle scene actor, and compatibility for historical prop aliases. **The complete island build and all original island gameplay remain unfinished.**

#### Forge 1.20.1

- Synchronizes the shared 1.21.1 changes while retaining Forge API, save-data and resource-format adaptations. Fixes stack-count Mixin mappings in official-name development environments, adds actual mapped/SRG verification, and improves server startup, save and shutdown checks.
- Retains the two confirmed differences: no FLOW / BOLT armor trims or templates, and no dripstone filling a cauldron with Fish Pond Water.

## 0.6.3 - 2026-10-02

### 更新日志（中文）

**0.6.3 · Forge 1.20.1 适配与系统完善**

**升级前请备份完整存档。** 本次更新包含公共城镇预生成地图更新，可能覆盖玩家在公共区域摆放的家具、地板及其他改造；不能只备份农场。两个安装包分别用于 Minecraft 1.20.1 / Forge 与 Minecraft 1.21.1 / NeoForge，不能混装；不支持将 1.21.1 世界直接降级到 1.20.1。

#### 两个版本的共同内容

- 修正机器的白天、夜间与跨日生产计时，按天配方在对应早晨完成，并迁移旧机器的保存进度；完善孵化、树液采集、出货限制、自动化及多格设施的状态同步。
- 对齐作物额外产量与品质、混合种子季节池、乌鸦与稻草人、工具蓄力和消耗、淘盘奖励及钓鱼条件；补齐畜牧命名检查、住所条件与每日心情显示，修复新鸵鸟孵化器与既有鸡舍住所规则的冲突。
- 完善冒险家公会的讨伐公告板、吉尔奖励领取及马龙物品找回；扩展晶球、钓鱼宝箱、骷髅洞穴奖励和工具升级的数据定义及相关界面。
- 动画模型改用本模组的原生加载与播放，不再内嵌 GeckoLib；完善 NPC 动作、日程、寻路和交互，以及箱子、机器与家具的动画表现。
- 加入季节快捷栏、普通生存背包界面及 Jade 提示框主题，重制生命与体力 HUD，并更新相关图标、装饰材料和模型。
- 修复建筑放置预览、障碍反馈、室内空间与温室相关问题，更新公共城镇地图和公会设施；温室模板及旧存档土壤升级为模组泥土／耕地，保留已有作物、装修和耕地含水量。
- 修复批量放置方块时，后台光照线程并发读取调色板可能造成的崩溃；保持方块、生成顺序和光照规则不变。
- 接入 147 项姜岛方块资源及对应物品，包含家具、场景装饰、重型树液采集器、鸵鸟孵化器、火山地面开关与浇水冷却熔岩等交互；金色核桃记录可绑定所属农场。**这不代表姜岛整岛建造或全部原版玩法已经完成。**

#### Forge 1.20.1 适配

- 提供独立 Forge 安装包，适配物品数据、网络同步、事件、界面、渲染及可选模组集成，保持上述共同内容的逻辑一致。
- 修复迁移中的重复物品描述、产物气泡图标和伤害数字缺失、多格设施与屋檐异常阴影，以及相关输入、光照和方块状态兼容问题。
- 明确保留两项版本差异：Forge 包不包含 FLOW / BOLT 两套纹饰及模板；鱼塘水经滴水石灌注炼药锅的功能不移植。

### Update Log (English)

**0.6.3 · Forge 1.20.1 Support and System Refinements**

**Back up the entire save before updating.** The bundled public-town map update may overwrite furniture, flooring and other player changes in public areas; a farm-only backup is insufficient. Use the matching Minecraft 1.20.1 / Forge or Minecraft 1.21.1 / NeoForge package, not both. Directly downgrading a 1.21.1 world to 1.20.1 is not supported.

#### Shared Content

- Corrects daytime, overnight and multi-day machine timing. Day-based recipes finish on the appropriate morning, with migration of saved machine progress, and improves incubation, tapping, shipping restrictions, automation and multi-block state synchronization.
- Aligns crop extra yields and quality, seasonal Mixed Seeds pools, crows and scarecrows, tool charging and costs, panning rewards and fishing conditions. Adds livestock name validation, home checks and daily mood display, and fixes the new Ostrich Incubator's conflict with the existing coop home rule.
- Completes the Adventurer's Guild monster board, Gil's reward collection and Marlon's item recovery, and expands data definitions and interfaces for geodes, fishing treasure, Skull Cavern rewards and tool upgrades.
- Moves animated models to the mod's native loading and playback, without bundling GeckoLib, and improves NPC animation, schedules, navigation and interaction alongside chest, machine and furniture animations.
- Adds seasonal hotbar, normal Survival inventory and Jade tooltip themes, refreshes the health and energy HUD, and updates related icons, decorative materials and models.
- Fixes building previews, obstruction feedback, interior-space and greenhouse issues, and updates the public-town map and Guild facilities. Greenhouse templates and existing interiors use the mod's dirt/farmland, preserving crops, player furnishings and farmland moisture.
- Fixes a concurrent palette-read crash in background lighting during bulk block placement, without changing block states, generation order or lighting rules.
- Registers 147 Ginger Island block assets and their items, including furniture, scenery, the Heavy Tapper, Ostrich Incubator, volcano floor switches and watering-can lava cooling. Golden Walnut records can be bound to their owning farm. **This does not mean that the complete island build or all original island gameplay is finished.**

#### Forge 1.20.1 Support

- Ships a separate Forge package with adaptations for item data, networking, events, GUI, rendering and optional integrations, retaining the shared gameplay logic above.
- Fixes port-specific duplicate item descriptions, missing product-bubble icons and damage numbers, abnormal shadows on multi-block facilities and awnings, and related input, lighting and block-state compatibility issues.
- Retains two explicit version differences: the Forge package omits the FLOW / BOLT armor trims and templates, and does not port dripstone filling a cauldron with Fish Pond Water.

## 0.6.2 - 2026-09-19

### 更新日志（中文）

**0.6.2 · 农场大更新与沉浸式室内外传送**

- 重建农场初始化与生态填充，补齐标准、河流、森林、山顶、四角、荒野、海滩和草原等布局的地表、边界与可玩区域；源地图只作为生态统计参考，实际摆放会根据 Minecraft 地表、建筑和已占用空间重新生成。
- 加入农场每日生态流程：树木、树苗、灌木、牧草、杂草、树枝、石块、矿点和大型障碍物按区域与季节生成，避免道路、地板、建筑和玩家已有布置被覆盖；旧农场支持渐进式补齐，不重置玩家的农场建设。
- 接入海滩补给箱、森林和荒野农场的专属生态服务，并补充农场报告、预制结构和温室蓝图；温室会按旧档状态修复或迁移，保留已有室内内容。
- 补齐荒野农场专属魔像及铱质变体，按玩家战斗等级计算属性、战利品和生成距离；同时保护模组方块不被流动液体冲毁。
- 完善季节树叶、牧草、灌木和农场地表的独立材质选择，修复冬季常青树叶被错误隐藏以及树冠、雪层和地表光照异常的问题。
- 实装城镇门的沉浸式室内外传送：玩家靠近对应门时才准备门体和区块，门的开合、进出方向、NPC 使用和客户端状态保持同步；跨室内空间、农场、温室和城镇时保留安全落点、方向与传送冷却，失败时不会把玩家送入无效位置。
- 加入门口视角、第三人称、视锥、遮挡和着色器衔接修复，使穿门过程保持连续的画面与碰撞表现，并兼容 Sodium/Iris 的渲染路径。
- 新增农场补给、温室和生态相关的 GameTest 与运行时检查；清理本地源码契约测试入口，发布验证只保留实际行为测试和兼容性检查。

### Update Log (English)

**0.6.2 · Farm Overhaul and Immersive Indoor/Outdoor Travel**

- Rebuilds farm initialization and ecological painting for the Standard, Riverland, Forest, Hill-top, Four Corners, Wilderness, Beach and Meadowlands layouts. Source maps now guide regional ecology rates while Minecraft terrain, buildings and occupied space determine the actual placement.
- Adds the daily farm ecology pass for trees, saplings, bushes, pasture, weeds, twigs, stones, ore nodes and large obstacles. Roads, floors, buildings and existing player work are protected, and older farms are filled in progressively without resetting their construction.
- Connects Beach supply crates and the Forest and Wilderness farm services, and ships the farm reports, prefabs and greenhouse blueprints used by the new layouts. Greenhouses repair or migrate according to the existing save state while preserving interior contents.
- Adds the Wilderness Farm golem and its Iridium variant, with combat-level scaling, source-aligned loot and off-screen spawn distances, and protects mod blocks from being washed away by flowing fluids.
- Completes independent seasonal selection for leaves, pasture, bushes and farm surfaces, including the winter evergreen fix and corrections for canopy, snow-layer and terrain lighting.
- Ships immersive town-door travel. Door pairs prepare only when relevant chunks and players are nearby, while opening, traversal direction, NPC use and client state stay synchronized. Farm, greenhouse, town and other interior transitions keep a safe landing, facing and cooldown, and refuse unsafe destinations.
- Adds camera, third-person, frustum, occlusion and shader handoff fixes so crossing a doorway stays visually continuous and remains compatible with Sodium and Iris rendering paths.
- Adds farm, supply-crate, greenhouse and ecology GameTests and runtime checks, and removes the local source-contract test entry points from release verification in favor of behavior and compatibility coverage.

## 0.6.1fix2 - 2026-09-17

### 更新日志（中文）

**0.6.1fix2 · 农场系统、设施与兼容性修复**

- 按《星露谷物语》的规则重建农场初始化与每日杂物刷新，加入农场树枝、杂草、石块、草、树种、树苗、成树和大型障碍物的分布与扩散；地板、道路、建筑和其他已占用地块不会再刷出杂物，黄金时钟、季节、下雨和春季额外刷新也会参与结算。
- 完整接入可升级的背包垃圾桶。基础、铜、钢、金和铱等级分别返还 0%、15%、30%、45% 和 60% 的物品售价，升级、丢弃和退款均由服务端校验，并将垃圾桶操作接入相关物品栏界面。
- 加入迷你出货箱及其库存、菜单、动画和所有权逻辑；修正普通出货箱的盖子动画、交互与多人状态同步。
- 补齐分解机、木材削片机、迷你方尖碑和冰箱等设施，并更新熔炉、罐头瓶、织布机、油料制造机、种子生产器、虫饵盒等机器的模型、工作状态、朝向和配方表现。
- 加入硬质土壤、贫瘠耕地、农场树枝和季节树叶，重制农田边缘、肥料状态、松树树冠连接以及多组四季地形和树木资源。
- 补齐特别订单兑奖券的现场领取流程，加入特别订单板旁的兑奖券箱，并防止背包已满时丢失或重复领取；普通任务和特别订单完成时获得的兑奖券现在都有对应去向。
- 修复建筑蓝图在服务器上的预览与移动数据同步、宠物碗搬迁后重复生成、建筑模板错误借用其他方块材质，以及 Flashback 回放玩家触发持久玩家数据校验的问题。
- 修正 JEI 与箱子等容器界面的遮挡区域、槽位命中和 Shift 点击行为，并改进 NPC 在门口、家具、拥挤区域和跨区域路线上的寻路与落点处理。

### Update Log (English)

**0.6.1fix2 · Farm Systems, Facilities and Compatibility Fixes**

- Rebuilds farm initialization and daily debris updates around Stardew Valley's rules, covering twigs, weeds, stones, grass, tree seeds, saplings, mature trees and large obstacles. Floors, paths, buildings and other occupied tiles are protected, while the Gold Clock, season, rain and spring additions participate in daily updates.
- Completes the upgradeable backpack trash can. Basic, Copper, Steel, Gold and Iridium tiers reclaim 0%, 15%, 30%, 45% and 60% of an item's sell value. Upgrades, disposal and refunds are server validated, with trash controls added to the relevant inventory screens.
- Adds the Mini-Shipping Bin with inventory, menu, animation and ownership support, and corrects the standard Shipping Bin's lid motion, interaction and multiplayer state synchronization.
- Adds the Deconstructor, Wood Chipper, Mini-Obelisk and Fridge facilities, and updates models, working states, facing and recipe presentation for the Furnace, Preserves Jar, Loom, Oil Maker, Seed Maker, Worm Bins and related machines.
- Adds hard soil, infertile farmland, farm twigs and seasonal leaves, with revised farmland edges, fertilizer states, connected pine canopies and seasonal terrain and tree assets.
- Completes in-world collection for Special Order prize tickets, adds the ticket box beside the Special Orders Board, and prevents loss or duplicate claims when the inventory is full. Tickets earned from ordinary quests and Special Orders now both have their intended delivery path.
- Fixes dedicated-server blueprint preview and move synchronization, pet-bowl duplication after relocation, incorrect material sampling in building templates, and persistent-player validation triggered by Flashback replay viewers.
- Corrects JEI exclusion areas, container slot hit targets and Shift-click behavior, and improves NPC pathing and landing around doors, furniture, crowds and cross-area routes.

## 0.6.1fix1 - 2026-09-15

### 更新日志（中文）

**0.6.1fix1 · 稳定性与内容修复**

- 安全迁移旧版畜牧数据，包括动物、住所、产品、孵化进度和干草；迁移凭据会随新存档保存，避免出售、收取产品或重新安置后旧数据再次出现。住所缺失时会保留动物并暂停对应周期，修复建筑后可以继续安置。
- 修复 NPC 在限定活动区域内越界、日程切换后沿用失效路径、暂停期间计时错误，以及旧占位坐标覆盖正式路线的问题。
- 修复钓鱼特别订单的收集顺序：只统计玩家实际收到的物品，并在启用或关闭钓鱼小游戏时都能正确记录垃圾类目标。
- 修复建筑预览在主手、副手及重新连接后的同步，受保护的摆放食物不再错误给予物品或效果；节日边界允许正常坐下，同时仍能检测真正离场，复活节首次获胜奖励按玩家分别记录。
- 扩展箱子系统，加入大箱子、大石箱和祝尼魔箱，补充染色、整理及向已有堆叠填充等操作，并加强服务端存储校验与旧箱子兼容。
- 加入阅读文字缩放设置，并修正相关界面在不同窗口尺寸和 GUI 缩放下的排版、裁剪与交互坐标。
- 加入四季沙地、沙质耕地及完整肥料状态；沙质耕地会保留自身材质和掉落，支持作物、浇水与保水土，同时不会被洒水器自动浇灌。
- 补充诊所的浅青墙面、青绿色木梁和蓝色玻璃门；重制祖父神龛、木石箱、圆桌、台灯、落地灯和壁灯的模型、材质、碰撞、粒子与开关行为。

### Update Log (English)

**0.6.1fix1 · Stability and Content Fixes**

- Safely migrates legacy livestock data, including animals, homes, products, incubation progress and hay. Persistent import receipts prevent sold, collected or rehomed records from returning, while animals with missing homes remain recoverable.
- Fixes NPCs leaving bounded activity areas, retaining obsolete paths after schedule changes, advancing timers while paused, and preferring retired placeholder coordinates over official routes.
- Corrects fishing special-order collection so only items actually received are counted and trash objectives work with either fishing-minigame setting.
- Fixes blueprint-preview synchronization for either hand and reconnects. Protected placed food no longer grants items or effects, festival seats work inside event bounds, and first Egg Festival victories are tracked per player.
- Adds Big Chests, Big Stone Chests and Junimo Chests, with dyeing, sorting, fill-existing-stacks actions, server-side storage validation and compatibility for existing chest data.
- Adds a reading-text zoom setting and corrects the affected layout, clipping and pointer coordinates across window sizes and GUI scales.
- Adds seasonal sand and sandy farmland with complete fertilizer states. Sandy farmland keeps its material identity and drops, supports crops, watering and retaining soil, and remains excluded from sprinkler watering.
- Adds pale cyan clinic plaster, teal timber and a blue glass door, and refreshes the Grandpa's Shrine, wood and stone chests, round table, table lamps, floor lamps and wall lights with revised models, textures, collision, particles and switching behavior.

## 0.6.1 - 2026-09-14

### 更新日志（中文）

**0.6.1 · 宠物更新**

农场里终于有了可以认真照顾的小伙伴。这次更新围绕宠物的领养、日常生活和互动展开，并接入重建后的农场洞穴，修复旧档进洞与多人传送中的问题。

#### 宠物与日常照顾

- 加入五种猫、五种狗和两种乌龟，每个品种都有对应的模型、材质和选择图标。
- 开局可以选择并命名第一只猫或狗；还没有完成初始选择的旧农场，会在登录后的其他设置结束后补上选择界面。
- 宠物会在农场活动、休息和睡觉，雨天回到室内。猫、狗和乌龟使用各自的行为与动作，包括猫的洗脸、伏卧，狗的坐卧、喘气，以及乌龟的缩壳与探头。
- 抚摸宠物、给水碗添水可以培养感情；室外水碗在雨天自动蓄水。符合好感条件时，抚摸还有机会收到宠物带来的礼物。
- 猫和狗支持戴帽子、取回帽子；新增对应叫声、动作音效和互动表情。
- 达到领养条件后，可以在玛妮处领养更多宠物。新增宠物需要空闲水碗；罗宾出售木质、石质和干草三种水碗设施。
- 加入宠物管理界面，可以查看好感、照顾状态，修改名字、分配水碗和取下帽子。水碗接入建筑管理，支持搬迁与拆除。
- 蝴蝶粉支持在确认后送别宠物，并返还佩戴的帽子。
- 宠物记录跟随农场保存，领养费用、每日照顾和管理操作由服务端校验，避免重复请求产生重复领取或扣款。

#### 农场洞穴与传送修复

- 正式接入按原版地图关系重建的洞穴，使用矿井岩壁、土质地面与矿井灯笼，配套调整六个蘑菇盆和脱水机的位置。
- 修复建洞失败仍传送、旧存档只有建成标记却缺少实际房间时掉入虚空的问题。现在等待区块、光照、出口和安全落点就绪后再传送，失败时保留玩家在原处。
- 洞口支持走入触发传送，并保留右键操作；出口返回当前洞穴所属的农场。访问其他玩家农场时，不再误入自己的洞穴。
- 旧农场自动准备新洞穴，迁移箱子库存、蘑菇盆产物和能够容纳的玩家方块；保留旧房间作为备份，空间不足时停止迁移，不强行清空。后续补修不会整屋覆盖玩家布置。
- 洞穴绑定农场身份，转让不会更换洞穴；删除后重建不会再次导入同一份旧库存。已经搬走的赠送脱水机不会重复补发。

#### 附属开发

- 开放实验性宠物 API，允许附属登记新的种类、品种、模型、行为、声音与礼物，并接入本体的选择和管理流程；提供独立示例工程。
- 客户端与服务端登录时校验宠物定义，避免双方安装内容不一致。宠物附属需要与本体 0.6.1 配套安装；实验接口暂不承诺后续版本的二进制兼容。

#### 旧存档说明

农场洞穴升级自动进行，无需为此重开农场。实体形式的装饰物及第三方方块内部自定义的坐标关系不保证自动迁移，旧房间仍保留。洞穴接入不表示原版生产周期、果实池和氛围表现等全部差异已经处理完毕。

GitHub 上次公开版本为 0.5.6；从该版本升级还会包含下方 0.6.0 大更新中的系统和资源变化。洞穴迁移验证不等于整个 0.5.6 世界的升级验收，更新前请保留完整存档备份。

### Update Log (English)

**0.6.1 · The Pet Update**

#### Pets and Daily Care

- Added five cat breeds, five dog breeds and two turtles, each with its own model, texture and selection icon.
- Choose and name your first cat or dog during farm setup. Existing farms without an initial choice receive the selection screen after other login setup is complete.
- Pets roam, rest and sleep on the farm, taking shelter indoors when it rains. Cats, dogs and turtles have distinct actions, including grooming, lying down, panting and retreating into their shells.
- Build friendship through petting and watering their bowls. Outdoor bowls fill in the rain, and eligible pets can bring gifts when petted.
- Cats and dogs can wear hats. Added pet voices, action sounds and interaction expressions.
- Adopt additional pets from Marnie once eligible and with a spare bowl available. Robin offers wood, stone and hay bowl facilities.
- Manage names, friendship, daily care, bowl assignments and hats through the pet interface. Bowls support relocation and demolition through building management.
- Butterfly Powder lets you say goodbye after confirmation and returns the pet's hat.
- Pet records belong to the farm. Adoption payments, daily care and management requests are validated by the server.

#### Farm Caves and Safe Travel

- Connected the rebuilt cave to gameplay, with mine walls, earthen floors, lanterns and updated positions for the six mushroom boxes and dehydrator.
- Fixed entering a missing or unsuccessfully built room and falling into the void. Travel now waits for chunks, lighting, exits and a safe landing; a failed attempt leaves the player outside.
- Cave doors support walking through as well as right-clicking. Visiting another farm enters that farm's cave, and leaving returns to its entrance.
- Existing farms automatically prepare the new cave and migrate chest inventories, mushroom outputs and player blocks that fit. The original room remains as a backup; insufficient space stops migration instead of clearing belongings.
- Repairs no longer overwrite the entire room. Ownership transfers preserve the cave, recreated farms cannot import the same old inventory twice, and moving the gifted dehydrator does not grant another one.

#### Addon Support and Existing Worlds

- Added an experimental pet API and a standalone example for registering species, breeds, models, behaviors, sounds and gifts through the built-in pet flow. Client/server pet definitions are checked at login. Match pet addons to 0.6.1; future binary compatibility is not yet promised.
- Cave migration does not require a new farm. Entity-based decorations and custom absolute coordinates inside third-party block entities are not covered by generic migration; the original room is retained.
- This does not complete every difference in cave production timing, fruit selection or ambient effects.
- The previous GitHub release was 0.5.6. Upgrading from it also includes the broader 0.6.0 changes below. Cave migration tests do not establish compatibility for an entire 0.5.6 world; keep a full world backup before upgrading.

## 0.6.0 - Earlier development notes / 先前开发记录

以下保留 0.6.0 开发阶段的记录，其中“尚未发布”及升级说明描述当时状态；本次发布情况以上方 0.6.1 为准。

The following preserves the earlier development notes; unreleased-status wording describes that stage. See 0.6.1 above for this release.

### Update Log (English)

**0.6.0 — The Overhaul Update**

This update revisits much of everyday life in Starfield Pastoral: the way villagers move and respond to you, the feel of casting a fishing rod, the buildings you raise on your farm, and the mines beneath the Valley. Alongside new models and animations, we have reworked the systems behind those experiences.

**Highlights**

- Reworked villager models, individual walking styles, idle animations and reactions to nearby players.
- A rebuilt fishing sequence, from preparing a cast to showing your catch, with new equipment visuals and selectable bobber styles.
- Rebuilt ordinary mine floors, refreshed monsters, and revised exploration and combat rules.
- New farm-building workflows, reworked animal care and fish ponds, and a large aquarium for displaying your catches.
- Updated crops, terrain, building materials and furniture, with clearer interactions and more options for data packs and addons.

#### Before Updating

This version is not yet released. **The accompanying map and the upgrade procedure for existing worlds are still being finalized.** Some old building blocks and mine resources have been removed or replaced; the changes also affect building and animal save data. Do not assume that an existing world can be upgraded by simply replacing the JAR. The final release notes will include the supported upgrade procedure.

#### Villagers: Appearance, Movement and Daily Life

- Reworked models, hairstyles, clothing and textures across the villager roster, keeping each character's silhouette and appearance distinct.
- Added visible breathing, blinking and smoother transitions between actions. Characters with closed or obscured eyes retain their appropriate appearance; Evelyn, for example, keeps her usual closed eyes.
- Rebuilt walking animations so weight shifts through the body, with coordinated movement in the torso, shoulders, arms and head. Stride and rhythm vary with the character's age, build and personality, including distinct movement for children and heavier characters.
- Adapted skirts, robes and long hair to movement. George uses a wheelchair-specific set of animations, with rotating wheels, pushing motions and coordinated body movement when moving and turning.
- Idle villagers can notice a sustained gaze and glance or turn toward the player. Conversations use these turning animations too, including turning back afterward; a cooldown prevents repeated attention reactions.
- Reworked schedule execution, indoor/outdoor transitions and pathfinding. Fixed cases where changing the time left villagers following an obsolete destination or standing still, and corrected doorway and landing-height checks that could block transitions.
- Adjusted ground movement to avoid repeated jumping against block edges. Path searches share a per-tick budget, and failed routes wait before retrying instead of immediately searching again.
- Added schedule-linked activities with entry, looping and exit animations. Sam has activity definitions for guitar playing, handheld gaming, skateboarding, sweeping, sitting, sleeping and his saloon pool-table stance, including the corresponding props and work outfit. **These activities require mapped destinations and, where applicable, furniture; this is not a complete activity schedule for every villager.**

#### Fishing: From Cast to Catch

- Rebuilt the transitions between charging, casting, waiting for a bite, hooking, reeling in and presenting a catch. The player's grip and arm movement now work together with the rod and fishing line.
- Updated the in-world appearance of rods, bobbers, bait, tackle and catches, with three-dimensional models for supported equipment and fish.
- Added a bobber-style machine. Catching different fish species unlocks more styles, with a random-style option and matching line colors.
- Corrected fishing cleanup when changing the held item, moving between dimensions or leaving the game, so interrupted attempts do not leave an active session behind.
- Fixed treasure-chest settlement when the fishing minigame is skipped, preserving an earned treasure opportunity through the catch process.

#### Mines and Monsters

- Replaced the ordinary mine lobby and floors 1–120 with authored floor structures, including new walls, floors, mine fittings and decorations.
- Revised stone and ore placement, resource clusters, mining effort and energy rules against Stardew Valley's mechanics, while retaining the mod's established Minecraft pickaxe-tier speed adjustments.
- Reworked ladder checks, floor refreshes and resource persistence. Returning to a still-active floor preserves its state; rebuilding a floor no longer automatically replenishes previously emptied coal carts or backpacks.
- Reworked mine reward chests so opening and claiming are tracked separately for each player. One player's opened lid or claimed reward does not consume another player's reward, and reloading does not restore an already claimed reward.
- Revised barrel and crate drops, tool and weapon hits, and supported area attacks. Breaking the upper half or using an explosion resolves the container once and uses the actual player's reward eligibility.
- Reworked monster models and animations, with species-specific movement, attacks, flight, transformations and death sequences. Revised kill credit, drops and entity cleanup alongside them.
- This mine overhaul primarily covers the ordinary mines. Dangerous, infested, prehistoric and quarry-mine variants are not enabled. Slingshots remain unfinished; floors 40 and 70 currently award a Cutlass and a Tempered Broadsword instead.

#### Combat and Equipment

- Reworked the execution of existing sword, dagger and club attacks and skills, including damage, defense, critical hits, knockback and attack timing.
- Delayed hits, projectiles and continuing skill effects now retain the weapon state from the moment of activation. Switching weapons after using a skill no longer changes its subsequent damage.
- Corrected cooldown, interruption and cleanup behavior, including duplicate damage settlement and follow-up effects triggered by invalid hits.
- Reviewed registered weapon attributes and how professions, forging, rings and trinkets affect combat. These are revisions to the existing equipment and skill systems, not a new set of skills for every weapon.

#### Farm Buildings and Animals

- Rebuilt purchasing and placement for coops, barns, silos and fish ponds. Supported buildings offer a self-build manager or a prefab blueprint; fish ponds use the prefab route.
- Prefab placement includes a preview, orientation controls and space checks. Construction and upgrades have their own progress and presentation, including Robin's construction animations.
- Reworked upgrades, relocation and demolition, with shared records for costs, construction progress, ownership and management permissions.
- Rebuilt animal purchasing, housing, relocation and daily care, covering growth, feeding, produce, incubation, reproduction and home capacity.
- Updated building and animal management screens to reflect server-owned records. Revised checks around purchases, housing changes and produce collection to prevent inconsistent results from repeated or simultaneous operations.

#### Fish Ponds and Aquariums

- Reworked fish-pond breeding, population requests, capacity progression and produce. Fish species and the pond's actual state determine its output and water color.
- Replaced flat fish silhouettes with three-dimensional fish swimming and jumping in the pond. Visual movement is separate from breeding and reward calculation.
- Added a large aquarium to Willy's shop. Stock it with fish and decorations, with separate behavior for swimming fish and bottom-dwelling creatures and special display interactions for supported inhabitants.

#### Crops, Terrain and Furniture

- Reworked the growth stages and mature models of multiple crops, adding fuller stems, leaves, flowers, fruit and trellises that can be viewed from different sides.
- Updated grass, dark grass and dirt terrain with seasonal appearances, surface variants and material transitions, including support for slabs and stairs.
- Building grass remains grass when covered, shaded or exposed to fluids, grazing and tree growth. Mining it normally drops its own grass block, preserving the material used in a build.
- Expanded building and scene assets, including doors, windows, railings, roof materials, paving, road markings, benches and playground furniture, with corresponding placement and collision behavior.
- Corrected particle textures and material connections on affected blocks and model parts.

#### Interfaces, Interaction and Production

- Added contextual hints beside the crosshair for talking, gifting, reading, operating objects and harvesting. Supported conversation and reading targets also show when that interaction is already complete.
- Revised menu scaling, clipping, tooltip placement and pointer-coordinate handling so drawing and interaction use consistent coordinates across window sizes and GUI scales.
- Expanded data-pack control over machine processing times, passive production cycles, cask aging rates and Heavy Furnace coal consumption. Updated settings apply to subsequent production without restarting a batch already in progress.
- Fixed an extra-night delay in newly started tapper cycles and corrected cask remaining-time displays to account for the actual aging rate.
- Updated related JEI recipe displays and item variants, Jade production information, and resource validation. Corrected affected model references and missing resources that generated repeated warnings.

#### For Data-Pack and Addon Authors

- Extended NPC schedule and activity definitions, furniture support resolution and execution-control hooks for the shared NPC runtime. Existing extension entry points remain available.
- Extended building-family, residence, animal and facility integration with the new building and animal records, including namespaced content and persistent custom state.
- Added client HUD and daily-information APIs for luck, tomorrow's weather, birthdays, berry seasons, Traveling Cart and Bookseller visits, and tool-upgrade progress. Addon overlays can follow the mod's HUD position and scale.
- Added interaction-hint extension points and machine-wide production profiles. See the [production data-pack guide](docs/production-datapacks.md), [NPC runtime guide](docs/npc-runtime-architecture.md), [building and animal integration guide](docs/building-animal-addon-runtime.md), and [HUD API guide](docs/hud-addon-api.md).
- **New interfaces include experimental APIs.** Consult the documentation and maturity inventory when updating an addon; the `api.v1` package name does not by itself guarantee a stable contract. Existing custom mine integrations also need review because the old generator and related extension types have been removed or replaced.

### 更新日志（中文）

**0.6.0 · 大规模重制更新**

这次更新，我们重新打磨了星露谷里许多日常可见的细节：村民如何走路、如何回应你的目光，鱼竿怎样抛出、渔获怎样收起，农场建筑如何建成，以及矿井中的探索与战斗。伴随新模型和新动画，这些体验背后的系统也经历了一次大范围重做。

**本次重点**

- 重制村民外观、角色步态、待机动画，以及面向玩家的回看和转身动作。
- 重做从准备抛竿到展示渔获的钓鱼流程，更新装备表现，加入可选择的浮标外观。
- 重制普通矿井楼层与怪物，修订探索、采掘和战斗规则。
- 重做农场建筑、动物照料与鱼塘养殖，加入可以展示渔获的大型水族箱。
- 更新作物、地形、建筑材料与家具，补充交互提示和数据包、附属模组的扩展能力。

#### 更新前请留意

当前版本尚未发布，**配套地图与旧存档升级方式仍在确定中**。本次移除或替换了部分旧建筑方块与矿井资源，也涉及建筑和动物存档数据的变化，不能默认通过直接替换 JAR 完成旧世界升级。正式发布时会补充支持的升级方式。

#### 村民：外观、动作与日常生活

- 大范围重制村民模型，重新刻画发型、服装与像素材质，保留各自的轮廓和外貌特点。
- 加入更明显的呼吸、眨眼，以及动作之间的平滑过渡。闭眼或眼部被遮挡的角色保留对应表现，例如艾芙琳仍保持平时闭着眼睛的样子。
- 重做行走动画，让躯干、肩膀、手臂与头部共同参与重心变化。根据年龄、体型和性格调整步幅与节奏，为儿童、较丰满的角色等制作不同的步态。
- 为裙摆、长袍和长发适配运动。乔治使用独立的轮椅动作，移动和转向时由车轮转动、双手推动与身体动作共同完成。
- 待机中的村民被持续注视后，会回头或转身看向玩家；聊天时同样使用转向动画，结束后再转回原方向。回看反应设有间隔，避免反复触发。
- 重做日程执行、室内外路线衔接与寻路。修复调整时间后仍追赶过期目的地或停在原地的情况，以及门口判定、传送落点高度导致的通行问题。
- 调整地面移动，避免蹭到方块边缘就反复起跳。多个 NPC 共用每刻的寻路预算，失败路线间隔重试，减少集中搜索与连续失败重试造成的负担。
- 加入与日程关联的活动系统，支持进入、持续和退出动作。山姆已配置弹吉他、玩掌机、滑板、扫地、坐下、睡眠和餐吧台球桌旁站姿等活动，配套制作了道具与工作服。**活动仍需对应的地图点位，坐躺等还需要家具；这不代表所有村民的专属活动日程都已完成。**

#### 钓鱼：从抛竿到收获

- 重做蓄力、抛竿、等待、上钩、收线与展示渔获之间的动作衔接，让玩家的握持和手臂动作与鱼竿、鱼线配合。
- 更新鱼竿、浮标、鱼饵、钓具与渔获的场景表现，为已适配装备和鱼类使用立体模型。
- 加入浮标外观选择机，根据已钓获的鱼类种类解锁更多样式，支持随机外观与对应的鱼线颜色。
- 修正更换手持物品、切换维度和离开游戏时的钓鱼取消与清理，避免中断后仍残留进行中的钓鱼状态。
- 修复跳过钓鱼小游戏时的宝箱结算，让已获得的宝箱机会正确保留到收获流程。

#### 矿井与怪物

- 普通矿井大厅与 1–120 层改用重新制作的楼层建筑，更新岩壁、地板、矿井构件和场景装饰。
- 对照星露谷原版修订石头、矿石与资源簇分布，以及采掘次数和能量规则，同时保留本模组既定的 Minecraft 镐等级速度调整。
- 重做梯子判定、楼层刷新和资源保存。重新进入仍有效的楼层会保留其状态，楼层重建也不会自动补回已经取空的煤炭矿车或背包。
- 重做矿井奖励箱，按玩家分别记录开启与领取。一位玩家打开箱盖或取走奖励，不会消耗其他玩家的奖励；重新加载也不会恢复已领取的奖励。
- 修订桶与板条箱的掉落、工具和武器命中，以及已适配的范围攻击。破坏上半部分或使用爆炸时，同一个容器只结算一次，并采用实际破坏者的奖励资格。
- 重制怪物模型与动画，按物种制作移动、攻击、飞行、变形与死亡表现，同时修订击杀归属、掉落和实体清理。
- 本次矿井重制以普通矿井为主，尚未开放危险、感染、史前和采石场矿洞等变体。弹弓仍待制作，第 40、70 层暂以弯刀和淬火阔剑作为奖励。

#### 战斗与装备

- 重做现有剑、匕首和棍棒的普攻与技能执行，修订伤害、防御、暴击、击退和攻击时机。
- 延迟命中、投射物和持续技能效果保留释放瞬间的武器状态；释放后切换武器，不再改变该技能后续的伤害。
- 修正冷却、打断与结束清理中的问题，包括重复伤害结算，以及无效命中错误触发后续效果。
- 核对已注册武器的属性，以及职业、锻造、戒指和饰品对战斗结果的影响。本轮是对既有装备与技能系统的修订，并非为每把武器新增一套技能。

#### 农场建筑与动物

- 重做鸡舍、畜棚、筒仓和鱼塘的购买与放置流程。适用建筑可选择自建管理器或预制建筑蓝图；鱼塘采用预制方案。
- 预制建筑支持放置预览、朝向调整与空间检查，建造和升级拥有对应的进度与表现，并接入罗宾的施工动画。
- 重做升级、搬迁和拆除流程，统一记录费用、施工进度、建筑归属与管理权限。
- 重做动物购买、入住、搬家与日常照料，涵盖成长、喂食、产物、孵化、繁殖和住所容量。
- 更新建筑与动物管理界面，以服务端记录显示实际状态；修订购买、住所变更和产物领取检查，防止重复或同时操作产生不一致结果。

#### 鱼塘与水族箱

- 重做鱼塘繁殖、扩容请求、容量提升与产物规则，由鱼种和实际养殖状态决定产出与水色。
- 将鱼塘中的平面鱼影替换为立体鱼模型，展示游动与跳跃；视觉运动与繁殖、奖励结算分别处理。
- 在威利的商店加入大型水族箱，可以放入鱼类与装饰物。游泳鱼类与底栖生物采用不同的活动方式，部分生物还支持特殊展示交互。

#### 作物、地形与家具

- 重制多种作物的生长阶段与成熟模型，补充枝叶、花果和支架，让植株从不同方向观看都有对应结构。
- 更新草地、深色草地和泥土地形，加入季节外观、表面变体与材质过渡，并适配半砖和楼梯。
- 建筑草地方块在覆盖、阴暗、流体、啃食和树木生长影响下仍保持草地；正常挖掘掉落对应的草地方块，保留建筑使用的材质。
- 扩充建筑与场景资产，包括门窗、栏杆、屋顶材料、铺装、道路标线、长椅和游乐设施，并适配放置与碰撞行为。
- 修正部分方块和模型部件的粒子贴图、材质衔接问题。

#### 界面、交互与生产

- 在准星旁补充交谈、送礼、阅读、操作与收获提示；已适配的交谈和阅读对象还会显示该项交互是否已经完成。
- 修订界面缩放、裁切、提示位置与鼠标坐标处理，让不同窗口尺寸和 GUI 缩放下的绘制与操作使用一致坐标。
- 扩展数据包对机器加工时间、被动生产周期、陈酿速率与重型熔炉煤耗的配置。新配置用于后续生产，不会重置已经开始的加工任务。
- 修复树液采集器新周期额外多等一夜的问题，并让陈酿桶按实际陈酿速率显示剩余时间。
- 更新相关 JEI 配方与物品变体显示、Jade 生产信息和资源校验，修正部分会持续产生警告的模型引用与资源缺失。

#### 给数据包与附属模组作者

- 扩展 NPC 日程、活动定义、家具支撑解析与动作控制接口，接入共享 NPC 运行系统，并保留既有扩展入口。
- 扩展建筑族、住宅、动物与设施的接入方式，使新建筑和动物记录支持命名空间内容与自定义持久状态。
- 新增客户端 HUD 与每日信息接口，提供幸运、明日天气、生日、浆果季、旅行货车、书商到访与工具升级进度；附属界面可跟随本模组 HUD 的位置和缩放。
- 补充交互提示扩展入口和按机器配置的生产规则。用法见[生产数据包指南](docs/production-datapacks.md)、[NPC 运行系统指南](docs/npc-runtime-architecture.md)、[建筑与动物接入指南](docs/building-animal-addon-runtime.md)及 [HUD 接口指南](docs/hud-addon-api.md)。
- **新增接口中仍包含实验性 API。** 更新附属时请核对文档与成熟度清单，不能仅凭 `api.v1` 包名假定契约稳定。旧矿井生成器及相关扩展类型已有移除或替换，自定义矿井附属也需要检查适配。

## 0.5.6 - 2026-08-14

### Update Log (English)

#### Caroline, The Sunroom And Tea Bushes

- Added Caroline's original two-heart Sunroom event and six-heart Seed Shop event, including the green-tea vision sequence, original event timing and choices, localized dialogue for all 12 supported languages, Sunroom music and brook ambience, and the next-day Tea Sapling recipe letter.
- Added the complete Tea Bush lifecycle: Tea Saplings can be crafted and planted outdoors, in the greenhouse or in Garden Pots; bushes mature over 20 days, produce Tea Leaves during the final week of each season, remain productive through winter when sheltered, and work with automation, Jade and the crop-growth key.
- Added the original Tea Leaf processing route for the Keg and its artisan ingredient metadata, source-style Tea Sapling ingredients and tags, stage-specific two-block models, collision geometry and axe behavior. The permanent Sunroom bush can be harvested normally and removed for its sapling only after sustained chopping.
- Rebuilt Caroline's rain, Green Rain, clinic, Night Market, weekday and seasonal schedules from the original data using the supplied Minecraft coordinates and facings, with explicit Sunroom, Seed Shop, town, clinic, museum and beach routing.

#### Wizard Quest And NPC Reliability

- Repaired the Wizard Tower introduction so entering the tower or interacting with the Wizard can retry a failed start, commits the first-meeting flag only when the event reaches that command, and adds the new "An Eye Between Worlds" quest asking the player to bring an Eye of Ender.
- Made Wizard Tower entry recover the Wizard immediately at his active schedule position, and made NPC existence maintenance continue while Stardew time is paused. Ordinary NPCs whose unloaded entities disappeared are now recreated when a player re-enters the Valley.
- Isolated NPC entity-scan and forced-chunk caches per server level, and clear spawn, movement, dialogue-lock, event and client visibility state when leaving a world or stopping a server. This prevents NPCs from disappearing because another dimension or previous save reused process-local state.
- Corrected Pam's bus-driver check to use the actual data-defined driver point instead of a stale hard-coded coordinate, so reaching the scheduled bus stop position now enables boarding.

#### Dialogue, Resources And Runtime Fixes

- Fixed source-style direct dialogue responses such as the Feast of the Winter Star story: local response text is no longer sent as a server dialogue-node id, avoiding the overlong-payload crash while preserving paragraph breaks and player-name substitutions.
- Allowed authoritative resource snapshots from a newly joined server to replace same-version data retained from a previous session, preventing false resource-reload rejection when switching worlds or servers.
- Cleaned cutscene, fade, NPC visibility and cached client state on disconnect, and refreshed the bundled prebuilt Valley regions and manifest for the completed Sunroom content.
- Updated the public mod version to `0.5.6`.

### 更新日志（中文）

#### 卡罗琳、日光室与茶树

- 加入卡罗琳原版两心日光室剧情和六心杂货店剧情，接入绿茶幻视段落、原版节奏与选项、12 种语言对话、日光室音乐与溪流环境音，以及次日寄送的茶苗配方信件。
- 完整实现茶树生长周期：茶苗可制作并种在室外、温室或花盆中；20 天长成，每季最后一周产出茶叶，受庇护时冬季仍可生产，并接入自动化、Jade 和作物催熟按键。
- 加入原版茶叶的酿酒桶加工路线与工匠物品元数据、茶苗配方材料与标签、分阶段双格模型、碰撞箱和斧头交互。日光室的常驻茶树可正常采收，持续砍伐后才会移除并给予茶苗。
- 按原版数据和已提供的 Minecraft 坐标与朝向，重做卡罗琳的雨天、绿雨、诊所、夜市、工作日与季节日程，并补全日光室、杂货店、小镇、诊所、博物馆和海滩路线。

#### 法师任务与 NPC 稳定性

- 修复法师塔首次见面流程：进入法师塔或与法师交互时可重试启动失败的剧情，只在剧情真正执行到标记指令时才记录首次见面，并新增“世界之间的眼”任务，要求玩家为法师带回一枚末影之眼。
- 进入法师塔时会立即在当前日程位置恢复法师；NPC 存在性维护不再被星露谷时间暂停阻断。普通 NPC 因区块卸载而消失后，玩家重新进入星露谷时会自动重建。
- 将 NPC 实体扫描与强制加载区块缓存按服务端维度隔离，并在退出世界或停止服务端时清理生成、移动、对话锁、剧情与客户端可见性状态，避免其他维度或前一个存档的进程缓存造成 NPC 消失。
- 修正潘姆的巴士司机判定，改为使用数据中真实的司机点位，不再与过时的硬编码坐标比较；潘姆走到日程中的巴士站位置后即可上车。

#### 对话、资源与运行时修复

- 修复冬日星宴会节日故事等原版快速回复对话：客户端本地回复文本不再被当成服务端对话节点 ID 发送，避免超长网络载荷崩溃，同时保留分段和玩家姓名替换。
- 允许新连入服务端的权威资源快照覆盖客户端从上一个会话保留的同版本数据，避免切换世界或服务器时误报资源重载失败。
- 断开连接时会清理剧情、淡入淡出、NPC 可见性和客户端缓存，并刷新内置星露谷区域与清单以包含完整的日光室内容。
- 将公开模组版本更新为 `0.5.6`。

## 0.5.5fix2 - 2026-08-08

### Update Log (English)

#### Pierre Event, Schedule And Mail

- Added Pierre's original six-heart event with the supplied exterior and interior cameras, mapped actor routes, original dialogue pacing, source friendship requirements and the original `+70` / `-500` choice consequences.
- Extracted and registered the original `ragtime` music used by the event instead of substituting another track. Pierre's three-heart Blueberry Tart letter and all new event and schedule text use the original localized source across all 12 supported languages.
- Rebuilt Pierre's regular, Friday, rain and Green Rain schedules from the original schedule data while preserving the existing Desert Festival route and supplied festival coordinates.

#### Cutscene And Asset Reliability

- Cutscene actors using authored navigation now recognize closed wooden doors as valid route cells, open them while approaching and close them after passing. The presentation remains local to the player watching the private cutscene, so multiplayer players do not alter one another's doors.
- Corrected inclusive block-corner handling for cutscene trigger regions, allowing single-block and narrow doorway triggers to detect the player's actual block-centered position reliably.
- Renamed the mixed-case `textBox.png` GUI resource and its reference to a consistently lowercase path, preventing crashes on case-sensitive filesystems.
- Extended the actor-map generation data for Pierre's event and schedule, and updated the public mod version to `0.5.5fix2`.

### 更新日志（中文）

#### 皮埃尔剧情、日程与信件

- 加入皮埃尔原版六心剧情，接入已提供的门外与门内镜头、演员路线、原版对话节奏、好感触发条件，以及选项对应的 `+70` / `-500` 好感变化。
- 从本地原版音频库提取并注册剧情实际使用的 `ragtime` 音乐，不再使用替代曲目。皮埃尔三心蓝莓千层酥配方信，以及新增剧情和日程文本，均使用全部 12 种语言的原版本地化源文本。
- 依据原版日程数据重做皮埃尔普通日、周五、雨天和绿雨日程，同时保留已有的沙漠节路线与已提供点位。

#### 剧情与资源稳定性

- 使用剧情寻路的演员现在会将关闭的木门识别为可通行路径，靠近时自动开门，通过后自动关门。该表现仅对正在观看私人剧情的玩家生效，多人游戏中不会相互改变门状态。
- 修正剧情触发区域对方块边界的包含规则，让单格与狭窄门口触发区可以稳定识别位于方块中心的玩家。
- 将大小写混用的 `textBox.png` GUI 资源及其引用改为统一的小写路径，避免在大小写敏感文件系统上崩溃。
- 扩展皮埃尔剧情与日程的点位图生成数据，并将公开模组版本更新为 `0.5.5fix2`。

## 0.5.5fix1 - 2026-08-08

### Update Log (English)

#### Stardew Fonts, Menus And HUD

- Added a source-driven Stardew font system with original glyph atlases, metrics and distinct dialogue, small-text and sprite-text roles. It supports every one of the project's 12 languages and includes an optional smoother Simplified Chinese font mode.
- Migrated the affected menus, dialogue boxes, letters, shops, quest log, casino games, mastery screen, HUD elements and world indicators to the correct font role and source scale. Text measurement, wrapping, truncation and input-box rendering now use the same active font instead of language-specific width guesses.
- Rebuilt the player menu's animal page with server-authoritative farm-animal data, original-style animal sprites and per-animal friendship, petting, auto-petting and Animal Cracker status. Multiplayer clients only receive animals they are allowed to manage.
- Corrected HUD anchoring and layering for the time/money box, quest icon, messages and several scaled screens, and added the missing original interface slices used by the updated layouts.

#### Tools, Energy And Farming Fixes

- Made stamina costs atomic and server-authoritative across the hoe, watering can, pickaxe, fishing rod, trees, resource clumps and animal tools. Actions now verify the full cost before changing the world or granting rewards, and insufficient stamina is reported through the Stardew HUD.
- Fixed fishing casts so rejected, duplicate and festival-controlled casts cannot consume energy incorrectly or start without paying their cost.
- Garden Pots placed in rain now begin watered, and their fertilizer overlay is rendered from the pot block entity at the raised soil surface so it remains visible and correctly aligned.
- Removed duplicate payment from coop and barn construction/upgrade application. The manager blocks now apply only a previously validated, already-paid transaction, preventing a second charge or inconsistent construction state.

#### NPC Events, Schedules And Mail

- Added Gus's original four-heart event with the supplied Stardrop Saloon camera and actor route, including the correctly substituted player-name prompt and safe cutscene cleanup.
- Rebuilt Gus's regular schedule and Pam's available regular routes from the supplied world coordinates while retaining their existing Desert Festival behavior. Pam's nine-heart house event remains intentionally deferred until the house-upgrade system is implemented.
- Restored the original Gus and Pam cooking letters and recipe delivery at their source friendship thresholds. Mail content and player-name substitutions now come from the original localized data instead of rewritten text.
- Updated the affected event, schedule, dialogue, mail and interface text across German, English, Spanish, French, Hungarian, Italian, Japanese, Korean, Brazilian Portuguese, Russian, Turkish and Simplified Chinese.

#### Runtime And Presentation Reliability

- Added a shared temporary-GUI visibility coordinator for cutscenes, fades and animal-management screens, preventing overlapping screens from restoring or hiding the HUD out of order. State is cleaned up on completion, interruption, logout and world changes.
- Hardened cutscene playback and skipping so command failures abort safely, release fades and GUI ownership, and do not strand players in a hidden-HUD state.
- Shortened the combat-collapse presentation, moved several system notices from chat/action-bar text into the proper Stardew dialogue or HUD presentation, and prevented internal festival shop identifiers from being exposed to players.
- Corrected Winter Star availability notices, Secret Santa name replacement, decoration-style payload validation and several font, tooltip and scaled-screen presentation edge cases.
- Added tracked asset-generation tooling for the Stardew font atlas and pasture-grass model pipeline while keeping local tests, raw source material and Gradle caches outside the release repository.
- Updated the public mod version to `0.5.5fix1`.

### 更新日志（中文）

#### 星露谷字体、菜单与 HUD

- 新增由原版数据驱动的星露谷字体系统，接入原始字形图集与度量，并区分对话、小字和 Sprite Text 等字体规格；覆盖项目现有全部 12 种语言，同时提供可选的简体中文圆润字体模式。
- 将受影响的菜单、对话框、信件、商店、任务日志、赌场小游戏、精通界面、HUD 和世界提示迁移到正确的字体规格与原版缩放。文字测量、换行、截断和输入框渲染现在统一使用实际字体，不再依赖按语言猜测宽度。
- 重做玩家菜单中的动物总览页，使用服务端权威的农场动物数据与原版风格动物图像，显示每只动物的好感、抚摸、自动抚摸和动物饼干状态；多人客户端只会收到自己有权管理的动物。
- 修正时间/金钱框、任务图标、HUD 消息及多个缩放界面的锚点和层级，并补齐新版布局所需的原版界面切片资源。

#### 工具、体力与农业修复

- 将锄头、喷壶、镐、鱼竿、树木、资源障碍和动物工具的体力消耗改为原子化、服务端权威结算；执行动作前必须能够完整支付体力，体力不足时通过星露谷 HUD 正确提示。
- 修复钓鱼抛竿结算，被拒绝、重复或被节日接管的抛竿不再错误扣除体力，也无法绕过体力消耗启动钓鱼。
- 雨天放置的花盆现在会自动润湿；肥料覆盖层改由花盆方块实体在抬高后的土壤表面渲染，保证可见并与盆土正确对齐。
- 移除鸡舍和畜棚建造/升级应用阶段的二次付款；管理方块只应用已经验证且已经付款的事务，避免重复扣款或建筑状态不一致。

#### NPC 剧情、日程与信件

- 加入格斯原版四心剧情，接入已提供的星之果实餐吧摄像机与演员路线，并修正选择提示中的玩家名称替换和过场清理。
- 按提供的世界坐标重做格斯普通日程和潘姆目前可接入的普通路线，同时保留既有沙漠节逻辑；潘姆九心房屋剧情会等房屋修缮系统完成后再接入。
- 恢复格斯和潘姆在原版好感阈值寄出的料理信件与配方发放；信件内容和玩家名称替换直接使用原版本地化数据，不再自写文案。
- 将相关剧情、日程、对话、信件与界面文本同步到德语、英语、西班牙语、法语、匈牙利语、意大利语、日语、韩语、巴西葡萄牙语、俄语、土耳其语与简体中文。

#### 运行时与表现稳定性

- 为过场、淡入淡出和动物管理界面增加统一的临时 GUI 可见性协调器，避免多个界面重叠时错误恢复或隐藏 HUD；结束、中断、退出和切换世界时都会清理状态。
- 加固剧情播放与跳过流程：指令异常时会安全终止、释放淡出和 GUI 所有权，不再把玩家留在永久隐藏 HUD 的状态。
- 缩短战斗倒地表现，将多项系统通知从聊天栏/动作栏迁移到正确的星露谷对话或 HUD，并阻止内部节日商店标识直接暴露给玩家。
- 修正冬日星盛宴可用性提示、神秘好友姓名替换、装饰风格网络请求校验，以及若干字体、Tooltip 和不同界面缩放下的表现问题。
- 加入可追踪的星露谷字体图集与牧草模型资源生成工具，同时继续把本地测试、原始素材和 Gradle 缓存排除在发布仓库之外。
- 将公开模组版本更新为 `0.5.5fix1`。

## 0.5.5 - 2026-08-07

### Update Log (English)

#### Garden Pot And Evelyn

- Added the Garden Pot as a complete utility facility with its original item, block model, watered appearance, description and crafting unlock. It accepts Stardew and compatible Minecraft crops and allows crops from every season wherever the pot is placed.
- Rendered potted plants as a single uniformly scaled crop rooted on the pot's soil surface, including two-block-tall crops, while keeping the actual crop blocks available for normal growth and interaction. Fertilizer and watering overlays now align with the pot's raised soil instead of a full block.
- Preserved mature crops in the world until a player harvests them or connected automation extracts them. Garden Pots no longer replace mature plants with output bubbles, and automation harvests regrowing crops without destroying their next growth cycle.
- Added direct and piped seed, fertilizer, bone meal, water and harvest support. Each pot exposes a 100 mB water input, accepts bone meal only for compatible non-Stardew crops, supports the F8 day-advance path, and reports the contained crop through Jade.
- Completed Evelyn's four-heart cookie event and source-aligned daily schedule. Completing the Pantry now unlocks her wake-up visit, which safely grants one Garden Pot and its crafting recipe even when the cutscene is skipped; a full inventory drops the gift at the player's feet instead of losing it.

#### Farming, Fertilizer And World Assets

- Rebuilt fertilizer application, persistence and networking around one authoritative service. Stardew farmland and Garden Pots now share the same placement rules, client rendering and Jade information, while chunk-scoped synchronization avoids stale cross-dimension entries and unnecessary full-cache scans.
- Corrected creative-mode farmland breaking so it no longer drops Yellow Dirt, and excluded Garden Pots from terrain conversion and farmland cleanup paths.
- Reworked pasture-grass models into four directional visual variants with split texture assets, preserving growth behavior while improving in-world presentation. Added the missing cowboy-hat model and texture set used by existing wearable content.

#### Animal Buildings And Configuration

- Moved coop and barn structural requirements into the data-driven building definitions, including scan ranges, enclosure and doorway checks, interior size and tier-specific facility counts. Existing invalid structures can now be revalidated through the building-manager interface.
- Removed the abandoned construction-delay state: valid purchases and upgrades activate atomically after payment, old constructing records migrate to usable buildings, and animal-shop availability is synchronized against the player's actual building state before purchase checks.
- Reorganized settings by ownership into client options and per-world server options, with one-time migration from the legacy common config. Added an in-game Starfield Pastoral settings page for visual effects, monster health bars, HUD layout, key bindings, fishing, clock speed, update checks and the community announcement.
- Fixed the normal stack-size policy at the project's intended 999 and moved internal building-balance values out of the player-facing configuration screen.

#### Community Center, Festivals And Runtime Fixes

- Added the original Junimo Star restoration cue, a silent refurbished Community Center interior and explicit cutscene cleanup. Interrupted restoration or goodbye effects now clear on completion, login and server shutdown instead of leaving stale screen fades or process-local state behind.
- Blocked ordinary fishing while attending an active festival while preserving the Fair fishing game and Festival of Ice contest. Active hooks and server fishing sessions are cleaned up when a festival takes control.
- Made the Fair slingshot game honor the player's configured movement keys, and moved development-only key handlers behind the non-production runtime check.
- Restored the original fixed mine-ladder base chance, repaired rejected or cancelled sleep transitions so their fade is released, and synchronized the affected interface, schedule, event and configuration text across all 12 supported languages.
- Updated the public mod version to `0.5.5`.

### 更新日志（中文）

#### 花盆与伊芙琳

- 将花盆完整注册为实用设施，补齐原版物品、方块模型、浇水后外观、描述与配方解锁。花盆可种植星露谷作物及兼容的 Minecraft 作物，并且无论放在哪里都允许种植任意季节的作物。
- 重新实现盆栽作物渲染：作物会以统一比例整体缩小，只渲染一次并准确落在花盆土壤表面；两格高作物同样按整体处理。肥料与喷壶提示也会贴合抬高后的盆土，而不是浮在整格方块顶部。
- 成熟作物会继续保留在花盆中，直到玩家收获或外接自动化主动提取；不再提前清空作物并冒出产物气泡。可重复收获作物经管道采收后也会保留下一轮生长状态。
- 接入种子、肥料、骨粉、水与产物的手动和管道交互。每个花盆提供 100 mB 水槽；骨粉只催熟兼容的非星露谷作物，同时支持 F8 天数快进，并由 Jade 统一显示内部作物信息。
- 完成伊芙琳四心饼干剧情及其原版日程。完成茶水间后会解锁她清晨拜访农场的剧情；正常播放或跳过剧情都会安全发放 1 个花盆并解锁配方，背包已满时花盆会掉在玩家脚边而不会丢失。

#### 农业、肥料与世界资源

- 将肥料施用、存档与网络同步收束到同一套权威逻辑。星露谷耕地和花盆共用正确的施肥规则、客户端渲染与 Jade 信息；按区块同步可避免跨维度残留数据及无意义的全缓存扫描。
- 修复创造模式破坏星露谷耕地仍掉落黄土的问题，并让花盆绕开地形转换与耕地清理逻辑。
- 将牧草模型重制为四种带方向变化的外观，并拆分对应纹理资源，在保留生长逻辑的同时改善场景表现；同时补齐现有牛仔帽内容所需的模型与纹理。

#### 动物建筑与设置系统

- 将鸡舍和畜棚的结构要求迁入数据驱动的建筑定义，包括扫描范围、封闭性、门、内部空间和各等级设施数量；失效建筑现在可以在建筑管理界面重新验证。
- 移除已废弃的施工等待状态：结构验证与付款成功后建筑或升级会原子化生效，旧存档中的施工中记录会迁移为可用建筑；购买动物前也会先同步玩家真实的建筑状态。
- 按配置归属重新拆分客户端设置和世界服务端设置，并提供旧 common 配置的一次性迁移。新增游戏内“星田牧歌设置”界面，可调整视觉效果、怪物血条、HUD 布局、按键、钓鱼小游戏、时间速度、更新检查与社区公告。
- 将普通物品堆叠上限固定为项目预期的 999，并从玩家设置界面移除内部建筑平衡参数。

#### 社区中心、节日与运行时修复

- 接入原版祝尼魔之星修复音乐，并让彻底翻新后的社区中心室内保持安静；修复和告别过场现在会在结束、重新登录或服务端关闭时明确清理，不再残留全屏淡入淡出或跨存档运行状态。
- 参加节日期间禁止普通钓鱼，但保留秋季展览会钓鱼小游戏与冰雪节钓鱼比赛；节日接管时会清理已有鱼钩和服务端钓鱼会话。
- 秋季展览会弹弓小游戏现在遵循玩家自定义移动按键，开发专用按键处理也只会在非正式运行环境注册。
- 恢复原版固定的矿井梯子基础概率，修复睡眠请求被拒绝或取消后淡出效果不恢复的问题，并将相关界面、日程、剧情与配置文本同步到项目现有全部 12 种语言。
- 将公开模组版本更新为 `0.5.5`。

## 0.5.4fix3 - 2026-08-04

### Update Log (English)

#### Bug Fixes

- Restored StardewCraft's custom coal ore as an independent resource on every actual mining floor, including regular elevator floors and Skull Cavern mining floors. Coal now scales with traversable area, no longer replaces metal-node rolls, and keeps a one-node minimum without imposing a production cap. Mine generation version 23 refreshes affected floors.
- Restored source-style active dialogue topics after the Community Center boulder is removed, the Joja development form is viewed, new mine regions are reached, and the first-year Green Rain ends. Topic state remains isolated per player in multiplayer.
- Corrected gift-reaction dialogue priority so exact items, ordered context tags, positive/negative groupings and taste-specific lines resolve before generic reactions, including birthday variants.
- Restored Linus's winter and Desert Festival schedule dialogue, George's Desert Festival visitor dialogue, and the original legacy event ID for Linus's trash-cleanup special-order cutscene across all supported languages.
- Added regression coverage for coal distribution, active dialogue topics, gift-reaction priority, festival visitor dialogue, Linus schedules and legacy cutscene compatibility, and updated the public mod version to `0.5.4fix3`.

### 更新日志（中文）

#### Bug 修复

- 恢复 StardewCraft 自有煤矿石在所有实际采矿层的独立生成，包括普通矿井电梯层和骷髅矿洞采矿层。煤矿现在按可探索面积换算概率，不再占用金属矿节点名额；随机为零时保底一个，但不设产量上限。矿层生成版本升至 23，会刷新受影响的旧矿层。
- 恢复原版式世界变化对话话题：移除社区中心巨石、查看 Joja 发展申请、首次到达新矿区，以及第一年绿雨结束后，NPC 会在正确时间内做出反应；多人模式下话题状态按玩家独立保存。
- 修正送礼反应台词的原版优先级：精确物品、有序上下文标签、正面/负面分组和喜好等级专属台词会在通用反应前解析，并覆盖生日送礼变体。
- 恢复莱纳斯冬季与沙漠节日日程台词、乔治的沙漠节日访客台词，以及莱纳斯垃圾清理特别订单过场的原版旧事件 ID，并同步到全部受支持语言。
- 为煤矿分布、世界变化对话话题、送礼台词优先级、节日访客台词、莱纳斯日程和旧过场兼容性补充回归测试，并将公开模组版本更新为 `0.5.4fix3`。

## 0.5.4fix2 - 2026-08-04

### Update Log (English)

#### Bug Fixes

- Repaired farm-resource ownership for coops, barns, silos and fish ponds. Team members now manage the farm that contains the building, legacy records are migrated to the correct owner, and relocations cannot cross farm ownership boundaries.
- Persisted same-day farm activity and included farms visited by teammates in daily settlement, so crops, animals, hay and ponds continue updating when the farm owner is offline.
- Restored the Community Center exit portal after final refurbishment and repaired missing exits when entering the building or loading an older save inside it.
- Hardened shared festival confirmation and cutscene recovery. Late joiners no longer expand an active vote, disconnected participants are removed, and timeout or client playback failures no longer leave a festival permanently blocked.
- Corrected question-dialogue transitions, collective menu pausing and Stardew-style interface sounds, including removal of unintended sound overrides from Mayor Lewis's menus.
- Allowed birthday gifts to bypass the normal weekly gift limit, matching the original game's special birthday behavior.
- Restored the original daily-luck formula for Prismatic Slime spawns and corrected its combat profile.
- Added regression coverage for farm ownership and settlement, fish ponds, Community Center restoration, festivals, dialogue menus, birthday gifts and mine monsters, and updated the public mod version to `0.5.4fix2`.

### 更新日志（中文）

#### Bug 修复

- 修复鸡舍、畜棚、筒仓和鱼塘的农场资源归属。队友现在会管理建筑所在的农场，旧存档中的错误归属会迁移到正确主人，搬迁时也不会跨越农场归属边界。
- 持久化当天的农场活跃状态，并让队友访问过的农场参与每日结算；即使农场主人离线，作物、动物、干草和鱼塘也会正常更新。
- 修复社区中心完成最终翻新后出口传送门被覆盖的问题；进入社区中心或在其中载入旧存档时，也会自动补回缺失的出口。
- 加固多人节日确认与过场恢复流程：迟到玩家不会扩大已开始的投票，掉线玩家会被移出等待列表，超时或客户端播放失败也不会再让节日永久卡死。
- 修正问题对话的切换时机、菜单集体暂停和星露谷风格界面音效，并移除刘易斯菜单中非预期的音效覆盖。
- 生日礼物现在可以绕过通常的每周送礼次数上限，与原版的生日特殊规则一致。
- 恢复五彩史莱姆按每日运气计算的原版生成公式，并修正其战斗属性。
- 为农场归属与每日结算、鱼塘、社区中心修复、节日、对话菜单、生日礼物和矿井怪物补充回归测试，并将公开模组版本号更新为 `0.5.4fix2`。

## 0.5.4fix1 - 2026-08-02

### Update Log (English)

#### Combat Correctness And Weapon Skills

- Reworked weapon-hit settlement into explicit preparation, evaluation and application phases. Ordinary attacks, authored skill damage, delayed projectiles and cross-dimension hits now share one authoritative result without duplicated damage, effects or rewards.
- Moved the remaining built-in weapon skills onto runtime-owned execution state. Multi-stage thrusts, rushes, counters, marks, damage-over-time effects and finishers now commit cooldowns only after a valid start and clean up correctly when interrupted.
- Added deterministic arbitration for attack recovery, movement, displacement, knockback and per-target hit cooldowns, preventing competing skills or stale trackers from moving players and applying late hits after their context is gone.
- Corrected source-style weapon speed, critical-hit, knockback, forge and passive-effect boundaries. Equipment protection, negative-status resistance, rings and cross-dimension native attacks now resolve at the intended phase instead of being applied twice.
- Hardened projectiles, bombs, poison, fire, freeze and long-lived skill effects so ownership, weapon snapshots, target validity and presentation remain consistent across death, logout and dimension changes.
- Removed superseded tracker implementations after their behavior was migrated, and expanded combat contract coverage around skill lifecycle, exact hit counts, damage assembly, presentation and server authority.

#### NPC Dialogue, Friendship And Events

- Rebuilt daily NPC dialogue selection around the original source priority: active event reactions, location-specific lines, rain, green rain, season/date/year, friendship thresholds and weekday dialogue are now evaluated in the same order.
- Fixed the `Sun` key collision that treated sunny weather as Sunday and caused villagers such as Haley to repeat the same line every day. Daily alternatives now use deterministic source-style selection and one-time branches remain consumed per player.
- Added persistent dialogue-event memory and response state, including recent-event reactions, weekly alternatives, question answers, mail flags and world-state branches. Multiplayer players retain independent dialogue history.
- Restored 216 missing vanilla dialogue entries and synchronized every affected line across all 12 shipped languages, including the shared rainy-dialogue table.
- Added source-aligned daily friendship processing, gift-mail and recipe-mail rewards, with migration-safe player data and server-authoritative delivery.
- Completed Linus's 50-point, 4-heart and 8-heart events and George's 6-heart event with the authored cameras, route points, music and English event IDs. Their regular schedules were rebuilt from the supplied world coordinates while retaining existing festival routes.

#### Story Quests, Museum And World Content

- Completed the non-marriage story-quest pass through the current task range, including persistent quest objectives, source-style mail and item delivery, and per-player completion checks.
- Added Robin's Lost Axe and Linus's Blackberry Basket as real quest items with world-ground displays that are hidden from players without the matching quest and can only be collected once per player.
- Implemented the Museum Lost Books system with a permanent Lost Book item, all 21 library positions, compact hovering indicators, per-player discovery state and deferred item consumption so collection feedback never plays over another GUI.
- Aligned the archaeology introduction, Secret Note story flags, event-seen aliases and cutscene preconditions so old numeric event IDs migrate to readable English IDs without breaking existing saves.
- Brought the Statue of Perfection and Statue of Endless Fortune onto the same utility-facility contract as other machines, including output bubbles, automation capabilities, pipe extraction and time-skip behavior.
- Corrected mine generation balance, monster profiles and naming, artifact and treasure rewards, fish-shop data, recipe unlock migration, animal catch-up processing and several fixed-map interaction edge cases.

#### Runtime, Multiplayer And Compatibility

- Tightened shared pause and overnight state synchronization so menu transitions, client acknowledgements and player vital updates do not leave the server clock or another player stuck.
- Reduced unnecessary persistent-data writes and hot-path work across combat, friendship, animals, mining and player state while preserving the original gameplay results.
- Expanded source-parity and regression tests for combat, NPC dialogue, schedules, friendship mail, quests, museum books, mining, animals, utilities, networking and time handling.
- Updated affected assets, sounds, quest/event data, schedules, mail, shops and translations for German, English, Spanish, French, Hungarian, Italian, Japanese, Korean, Brazilian Portuguese, Russian, Turkish and Simplified Chinese.
- Updated the public mod version to `0.5.4fix1`.

### 更新日志（中文）

#### 战斗正确性与武器技能

- 将武器命中结算进一步拆分为明确的准备、求值与应用阶段。普通攻击、技能伤害、延迟弹射物和跨维度命中现在共用唯一的服务端权威结果，不再重复造成伤害、状态或奖励。
- 将剩余内置武器技能迁移到由统一运行时持有的执行状态。多阶段突刺、冲刺、反击、标记、持续伤害与终结技只会在成功启动后提交冷却，并能在中断后正确清理。
- 新增攻击后摇、移动、位移、击退与单目标命中冷却的确定性仲裁，避免多个技能相互争抢位移，或已失效的旧 Tracker 在上下文结束后继续命中。
- 修正武器攻速、暴击、击退、锻造与被动效果的原版结算边界；装备防护、负面状态抵抗、戒指和跨维度原生攻击不再在错误阶段重复生效。
- 加固弹射物、炸弹、中毒、燃烧、冻结和长效技能状态，在死亡、退出与切换维度后仍能正确处理所有者、武器快照、目标有效性和客户端表现。
- 删除行为已迁移完成的旧技能 Tracker，并为技能生命周期、精确命中次数、伤害组装、视觉表现和服务端权威补充大量契约测试。

#### NPC 对话、好感与事件

- 按原版源代码优先级重做 NPC 每日对话选择：事件反应、地点专属、雨天、绿雨、季节/日期/年份、好感阈值和星期对话现在按正确顺序判定。
- 修复 `Sun` 同时被当作晴天与星期日造成的键冲突；海莉等 NPC 不再无论哪天都重复同一句话，每日候选会按原版方式确定性选择，一次性分支也会按玩家独立消耗。
- 新增持久化的对话事件记忆与回答状态，涵盖近期剧情反应、每周替换台词、问题答案、邮件标记和世界状态分支；多人玩家的对话历史彼此独立。
- 补回 216 条缺失的原版 NPC 对话，并将所有受影响文本和共用雨天对话表同步到项目现有的 12 种语言。
- 接入按原版规则执行的每日好感处理、礼物来信和配方来信奖励，同时保证旧存档迁移与服务端权威发放。
- 完成莱纳斯 50 点、4 心、8 心剧情和乔治 6 心剧情，接入已提供的摄像机、点位、音乐与英文事件 ID；两人的普通日程也按世界坐标重做，并保留已有节日日程。

#### 剧情任务、博物馆与世界内容

- 完成本轮非婚后剧情任务的连续补全，补齐持久化任务目标、原版式邮件与物品交付，以及按玩家独立保存的完成状态。
- 将罗宾丢失的斧头与莱纳斯的黑莓篮子注册为真正的任务物品和地面展示：无对应任务的玩家不可见，并且每名玩家只能领取一次。
- 实装博物馆遗失之书系统，加入正式的遗失之书物品、21 个藏书点、缩小后的悬浮提示、玩家独立发现状态和延后扣除逻辑，避免在其他 GUI 上叠加播放获得反馈。
- 对齐考古学入门、秘密纸条剧情标记、事件 ID 别名和过场前置条件；旧的数字事件 ID 会兼容迁移到可读的英文 ID，不破坏已有存档。
- 将完美之雕像与无尽财富之雕像接入和其他实用设施一致的规格，包括产物气泡、自动化能力、管道提取与时间快进行为。
- 修正矿井生成平衡、怪物配置与名称、古物和宝箱奖励、鱼店数据、配方解锁迁移、动物离线追赶及若干固定地图交互边界问题。

#### 运行时、多人兼容与质量保障

- 加固共享暂停和过夜状态同步，避免菜单切换、客户端确认或玩家生命数据同步异常导致服务端时间或其他玩家永久卡住。
- 减少战斗、好感、动物、采矿与玩家状态中的无效持久化写入和热路径工作，同时保持原有玩法结算结果。
- 为战斗、NPC 对话、日程、好感邮件、任务、博物馆藏书、采矿、动物、实用设施、网络和时间系统扩充原版一致性与回归测试。
- 将受影响的资产、声音、任务/剧情数据、日程、邮件、商店和翻译同步到项目现有全部 12 种语言：德语、英语、西班牙语、法语、匈牙利语、意大利语、日语、韩语、巴西葡萄牙语、俄语、土耳其语与简体中文。
- 将公开模组版本号更新为 `0.5.4fix1`。

## 0.5.4 - 2026-07-30

### Update Log (English)

#### Casino And “The Mysterious Qi”

- Implemented the complete original “The Mysterious Qi” scavenger hunt. Reading the corresponding Secret Note now starts the per-player quest chain through the tunnel safe, railroad box, Mayor Lewis's refrigerator and sand dragon, consuming a Battery Pack, Rainbow Shell, ten Beets and Solar Essence in the original order before delivering the Club Card by mail.
- Added the Casino as a fully managed location: entry and exit interactions, Club Card checks, per-player bouncer removal and access control, Casino music and time-pause behavior, Qi Coin HUD integration and multiplayer-safe state are all connected to the new public-map layout.
- Added the bouncer, Mr. Qi and casino prize seller with source-style one-time dialogue and per-player visibility. Hidden NPCs no longer retain collision, push the player or leak through Jade tooltips.
- Implemented CalicoJack in normal and high-stakes variants and the Slots minigame with source-derived rules, server-authoritative wagers and settlement, original-style sounds, animation timing and responsive interfaces that remain usable across GUI scales.
- Added the Club Computer/Farmer File statistics display, the Qi Coin exchange machine, the Casino prize shop and their original interaction semantics. Casino actions are rejected outside the Casino and interrupted minigames settle safely instead of refunding losing wagers.
- Added the Statue of Endless Fortune and Statue of Perfection as functional utility facilities with per-day output behavior, together with the source-style statue seller and casino rewards.
- Added separate red, purple and green Casino Firework items. They retain their original icons, names, descriptions, Qi Coin prices and stock while launching compatible Minecraft firework behavior.

#### Combat And Weapon Skills

- Rebuilt combat around one authoritative damage pipeline with explicit requests, outcomes, adjustments, healing and damage history. Immediate and delayed hits now share the same authorization and settlement rules instead of dispatching duplicate attack events.
- Migrated all 64 built-in weapon skills to a centralized handler registry and runtime. Per-player ticking, lifecycle cleanup, cooldowns and event routing are now deterministic and avoid the previous long chain of independent hot-path calls.
- Added immutable weapon-damage snapshots for delayed projectiles, marks, echoes and chained attacks, preventing later equipment changes or cross-dimension transitions from corrupting an already-authorized hit.
- Consolidated shared sword, club and dagger item behavior while preserving each weapon's Stardew data, skill identity and special presentation. Cross-dimension damage and healing now use consistent one-to-one values.
- Reworked skill state for thrusts, counters, marks, poison, burning, freezing, execution, resonance, starfall and other multi-stage effects, with stricter target validation and cleanup on death, logout and dimension changes.
- Added a dedicated weapon-skill presentation layer for first- and third-person animation, trails, particles, sound and synchronized impacts. Crescent Slash and Forest Blessing now use authored visual assets and deterministic network playback.
- Hardened rings, equipment attributes, fire protection, monster combat profiles, drops and names, and added broad regression coverage for damage, skills, projectiles, effects and lifecycle behavior.

#### Interaction System And World Content

- Added a semantic interaction-hint system for grab, gift, talk, look and harvest actions. The server resolves the exact block face or entity under the crosshair, while the client renders a compact time-faded hint only for the current target.
- Hints now support per-player completion state, completed styling, explicit suppression tags and priority-based addon providers. Portal and story interactions use the same presentation without revealing locked or unfinished content.
- Added a data-driven map-interaction platform with namespaced definitions, position and area targets, requirements, actions, dialogue, sounds and one-time read state. Definitions reload atomically and remain server-authoritative in multiplayer.
- Published addon APIs, JSON schemas, examples, validation scripts and an approval-map workflow for interaction hints and map interactions, so new content can be reviewed spatially before being synchronized into the game.
- Converted authored world interactions for the Qi quest, Casino, Secret Notes and other fixed-map content to the shared interaction infrastructure, reducing duplicated coordinate polling and inconsistent hint behavior.
- Improved object and NPC dialogue presentation, wrapping and one-time conversation handling. Interaction feedback now uses the intended Stardew-style dialogue or HUD path instead of chat spam.

#### Overnight, Pass-Out And Recovery

- Rebuilt the overnight sequence to follow the source order: all pending level-up pages are shown first, followed by the shipping summary when applicable, then the save screen and new-day transition.
- Reworked the Shipping Menu with source-style category tabs, item rows, money counting, animations, sounds and transitions. The level-up, saving and pass-out screens now share responsive layout rules across GUI scales and languages.
- Added the source collapse timeline for exhaustion and combat defeat, including drowsy, falling, prone and fade-to-black phases, instead of immediately teleporting the player.
- Added a persistent per-player recovery ledger for collapse, rescue, outcome and overnight settlement. Interrupted sessions can resume safely after disconnects or server restarts without duplicate fees, lost rewards or a permanently blocked day.
- Added coordinated hospital, island and mine rescue cutscenes and persistent pass-out mail/outcome data. Item loss, money loss, destination choice and near-bed exemptions are resolved once on the server.
- Hardened multiplayer overnight acknowledgements, sleep voting, time pausing, save timing and farm catch-up so one player, menu or manager failure cannot silently desynchronize the shared day.

#### Interfaces, Runtime And Quality

- Reworked building, fish-pond, silo, shop, confirmation and point-planning screens for reliable scaling, text wrapping and input placement. Long Russian, French and other localized strings no longer require a language-specific layout.
- Reduced combat and player-data hot-path work by replacing dozens of per-tick tracker calls with one runtime dispatcher, synchronizing only changed vitals during combat and marking persistent data dirty only when state actually changes.
- Added an asynchronous, cached Modrinth update check to the login notice. Players may permanently dismiss the community announcement, while an important notice still appears when the installed version is outdated.
- Removed the overpowered automatic Meowmere opening reward while retaining the weapon and its normal progression path.
- Fixed protected public-area and fish-pond placement handling so denied single- and multi-block placements cancel atomically and retain the original item stack.
- Fixed JEI collapsing quality-bearing crops and other Stardew items to a single iridium-quality entry; ingredient-list identity now preserves quality and flower colour while recipe lookups remain intentionally quality-agnostic.
- Removed obsolete gameplay debug commands and expanded automated coverage for Casino, Qi quests, combat, interactions, overnight recovery, UI scaling, networking, items and map resources.

#### Maps, Assets And Compatibility

- Advanced the bundled Stardew Valley public-map layout to version 12 and refreshed the managed region manifest. Updated public `.mca` files are installed through the existing hashed migration path without claiming player farm regions.
- Added Casino blocks, models, NPC assets, portraits, GUI textures, sounds, Qi Coin presentation, statues, fireworks and quest resources as standalone assets rather than runtime crops from source sheets.
- Updated every affected name, description, dialogue, hint, shop entry and interface string across all 12 shipped languages: German, English, Spanish, French, Hungarian, Italian, Japanese, Korean, Brazilian Portuguese, Russian, Turkish and Simplified Chinese.
- Expanded the public interaction and combat architecture documentation, data-pack examples, validation tools and project README, and updated the public mod version to `0.5.4`.

### 更新日志（中文）

#### 赌场与“神秘的齐先生”

- 完整实装原版“神秘的齐先生”寻物任务。阅读对应秘密纸条后会按玩家独立开启任务链，依次经过隧道保险箱、火车站箱子、刘易斯镇长的冰箱与沙漠巨龙，按原版顺序消耗电池组、彩虹贝壳、十个甜菜和太阳精华，最后通过邮箱发放会员卡。
- 将赌场接入为完整受管理区域：进出交互、会员卡校验、按玩家隐藏门卫与开放入口、赌场音乐、区域时间暂停、齐币 HUD 和多人状态均已连接到新版公共地图。
- 新增门卫、齐先生和赌场奖品商人，并按原版处理一次性对话与玩家独立可见性。对当前玩家隐藏的 NPC 不再保留碰撞、挤动玩家或通过 Jade 暴露提示。
- 实装普通与高额“卡利科杰克”二十一点以及老虎机小游戏：规则、下注与结算由服务端权威处理，接入原版风格的声音、动画节奏和响应式界面，在不同 GUI 缩放下均可正常操作。
- 新增赌场电脑/农场主档案统计、齐币兑换机、赌场奖品商店及其原版交互语义。离开赌场后无法伪造赌场操作，中途退出小游戏也会安全结算，不再错误返还已经输掉的下注。
- 新增可正常运作的无尽财富之雕像与完美之雕像，按日生成对应物品，并接入原版风格的雕像商人与赌场奖励。
- 将红色、紫色、绿色赌场烟花分别注册为独立杂项物品，保留原版图标、名称、描述、齐币售价与库存，并以兼容 Minecraft 的烟花行为发射。

#### 战斗与武器技能

- 将战斗重构为单一服务端权威伤害管线，明确区分伤害请求、结算结果、数值调整、治疗与伤害历史。即时命中与延迟命中现在遵循同一套授权与结算规则，不再重复触发攻击事件。
- 将全部 64 个内置武器技能迁移到统一 Handler 注册表和运行时。玩家 tick、生命周期清理、冷却与事件分发由单一入口确定性执行，移除了原本热路径中冗长的独立调用链。
- 为延迟弹射物、标记、回响和连锁攻击加入不可变武器伤害快照，避免攻击已经授权后因换装或跨维度导致伤害上下文被污染。
- 收拢剑、锤与匕首的共用物品行为，同时保留每件武器的星露谷数据、技能身份与特殊表现。跨维度伤害和治疗现在统一使用一比一数值。
- 重写突刺、反击、标记、中毒、燃烧、冻结、处决、共鸣、星落等多阶段技能状态，并加强目标校验，以及死亡、退出和切换维度时的清理。
- 新增独立的武器技能表现层，统一处理第一/第三人称动画、拖尾、粒子、声音与同步命中；弦月斩和森林祝福现已使用定制视觉资产与确定性网络播放。
- 加固戒指、装备属性、防火效果、矿井怪物战斗配置、掉落和名称，并为伤害、技能、弹射物、状态效果与生命周期补充大量回归测试。

#### 交互系统与世界内容

- 新增拾取、赠送、交谈、查看与收获五类语义化交互提示。服务端解析准星实际命中的方块面或实体，客户端只为当前目标显示紧凑且按时间渐显渐隐的提示。
- 提示支持玩家独立完成状态、完成后样式、显式禁用标签和带优先级的附属 Provider；传送与剧情交互共用同一套表现，同时不会向未解锁玩家泄露内容。
- 新增数据驱动地图交互平台，可通过命名空间定义坐标/区域目标、条件、动作、对话、声音和一次性阅读状态；所有定义原子 reload，并在多人游戏中由服务端权威裁定。
- 发布交互提示与地图交互的附属 API、JSON Schema、示例、校验脚本和点位审批图工作流，使新增内容可以先进行空间审核，再同步进入游戏。
- 将齐先生任务、赌场、秘密纸条及其他固定地图内容迁移到共享交互基础设施，减少重复坐标轮询与不一致的提示实现。
- 改进物体/NPC 对话的显示、换行与一次性对话处理，交互反馈改走对应的星露谷风格对话框或 HUD，不再滥用聊天栏。

#### 过夜、晕倒与救援

- 按原版顺序重做过夜流程：依次展示全部待处理技能升级页面；存在出货时再展示出货总结；最后进入存档画面并切换新一天。
- 重做出货总结界面，补全原版风格分类页签、物品行、金额滚动、动画、声音与转场；技能升级、保存和晕倒页面也统一适配不同 GUI 缩放与语言。
- 新增原版式体力耗尽/战斗倒地时间线，包含困倦、倒下、趴地与黑屏阶段，不再立即生硬传送玩家。
- 新增按玩家持久保存的恢复账本，覆盖倒地、救援、结果和过夜结算阶段。断线或服务器重启后可安全续接，不会重复扣费、丢失奖励或永久卡住当天。
- 新增医院、姜岛与矿井救援过场协调和持久化晕倒信件/结算数据；物品损失、金钱损失、救援地点和床边豁免只在服务端结算一次。
- 加固多人过夜 ACK、睡眠投票、时间暂停、保存时机和农场离线追赶，单个玩家、界面或管理器异常不再悄悄破坏共享日期同步。

#### 界面、运行效率与质量修复

- 重做建筑、鱼塘、筒仓、商店、确认框与点位规划界面的缩放、文字换行和控件定位；俄语、法语等较长文本不再依赖单独的语言特判。
- 将战斗与玩家数据热路径从数十个独立技能逐 tick 调用收敛为单一运行时，只在战斗中同步发生变化的生命数据，并仅在持久状态确实变化时标记存档为 dirty。
- 为登录公告新增异步且带缓存的 Modrinth 版本检查。玩家可以永久关闭社区公告，但安装版本过旧时仍会收到必要的更新提醒。
- 移除开局自动发放、强度过高的喵刀奖励，同时保留武器本身及其正常获取路径。
- 修复公共保护区与鱼塘保护的方块放置拦截；单方块和多方块放置被拒绝时会原子取消事务并保留原物品堆。
- 修复 JEI 将带品质作物及其他星露谷物品折叠为单一铱星条目的问题；物品列表保留品质与花色，配方查询则继续有意忽略品质。
- 移除过时的玩法调试指令，并为赌场、齐先生任务、战斗、交互、过夜恢复、界面缩放、网络、物品与地图资源扩充自动化测试。

#### 地图、资产与兼容

- 将内置星露谷公共地图布局推进到版本 12，并刷新受管理 region 清单。新版公共 `.mca` 继续通过带哈希的迁移流程安装，不会接管玩家农场 region。
- 补充赌场方块、模型、NPC 资产、肖像、GUI 贴图、声音、齐币表现、雕像、烟花与任务资源；运行时不再直接从原版大图临时裁切这些资产。
- 为当前发布的全部 12 种语言同步更新受影响的名称、描述、对话、提示、商店条目和界面文本：德语、英语、西班牙语、法语、匈牙利语、意大利语、日语、韩语、巴西葡萄牙语、俄语、土耳其语与简体中文。
- 扩充公开交互/战斗架构文档、数据包示例、校验工具与项目 README，并将公开模组版本号更新为 `0.5.4`。

## 0.5.3 - 2026-07-27

### Update Log (English)

#### Addon And Data-Pack Platform

- Added a generic, namespaced extension platform for future addons instead of special-casing any existing addon. Stable content IDs, typed references, aliases, deterministic ordering, conflict diagnostics, lifecycle freezing and atomic reload snapshots now form a shared foundation across the major game systems.
- Added compatibility-managed world, farm, player, NPC, animal, building, machine, location, festival-session and long-term progress state. Unknown platform-owned namespaces survive save/load while their addon is absent, and migration or cleanup remains explicit and previewable.
- Added public API maturity classification and binary compatibility baselines. New surfaces remain experimental until their documentation, independent consumers, runtime behavior, multiplayer semantics and migration evidence justify promotion.

#### Maps, Content And Production

- Added extensible locations, regions, map slots, world anchors, farm layouts, portals and building blueprints so new maps can be referenced by NPC schedules, festivals, fishing, forage, quests, music and travel without adding core coordinate branches.
- Added typed extension paths for crops, trees, managed animals, animal buildings, machines, production plans, fishing, fish ponds, mine monster profiles, combat events and transactional world events.
- Added synchronized Data Map food effects for arbitrary registered Minecraft or addon foods. Existing food items keep their own consumption behavior while Stardew energy, health, buffs and effects are applied by data.
- Replaced duplicated per-flavor juice and wine assets with shared tinted drink models while preserving legacy flavored output identities and quality presentation.

#### NPCs, Shops, Festivals And Progress

- Added namespaced NPC profiles, displays, entity resolution, lifecycle events, schedules, dialogue, gift tastes, friendship rewards, social rules and shop bindings.
- Fixed the Social tab crashing when a dateable core NPC was projected through the new display API. Unified profiles and legacy core capability data now keep fallback and addon-provided display metadata consistent, and the Russian tab label now reads “Relationships” instead of the ambiguous “Secular”.
- Added extensible currencies, compound costs, stock policies, products, server-authoritative purchase preparation and idempotent transaction handling.
- Added festival map overlays, participants, mechanics, activities, rewards, persistent sessions and epoch/revision synchronization, together with extensible progress domains, requirements, rewards and production events.

#### Multiplayer, Client Fallbacks And Diagnostics

- Added optional and required network-capability negotiation, bounded synchronized content snapshots, stale-revision rejection, disconnect cache cleanup and server-authoritative client views.
- Missing translations now fall back to readable stable IDs, and missing portraits or display resources no longer hide gameplay entries. A failed client snapshot refresh keeps the previous complete revision.
- Added extension diagnostics, state inspection and maintenance commands, failure isolation, deterministic random streams, bounded spatial indexes and performance budgets for high-frequency systems.

#### Examples, Compatibility And Verification

- Expanded the independent Java addon and data-pack examples into vertical samples covering maps, NPCs, shops, festivals, progress, animals, farming, machines, trees, fishing, mining, combat and world events.
- Added public API compatibility checks, per-type maturity review, atomic reload and legacy-state tests, fixed-commit external addon canaries and a stricter runtime smoke verifier.
- Verified a real graphical client joining a copied existing world on a dedicated server, forcibly disconnecting, reconnecting, re-negotiating capabilities, reloading player data and completing an orderly five-dimension save.
- Updated the public mod version to `0.5.3`.

### 更新日志（中文）

#### 附属模组与数据包平台

- 新增面向未来未知附属的通用命名空间扩展平台，不为任何现有附属增加专用判断。稳定内容 ID、强类型引用、别名、确定性排序、冲突诊断、生命周期冻结和原子 reload 快照现在共同服务于主要游戏系统。
- 新增由平台管理的世界、农场、玩家、NPC、动物、建筑、机器、地点、节日会话和长期进度状态。附属暂时缺席时，平台管理的未知命名空间数据仍可跨读写保存；迁移和清理必须显式预览后执行。
- 新增公共 API 成熟度分类与二进制兼容基线。新入口在文档、独立消费者、运行时、多人语义和迁移证据充分前继续保持实验状态，不因版本发布批量稳定化。

#### 地图、内容与生产

- 新增可扩展地点、区域、地图槽位、世界锚点、农场布局、传送和建筑蓝图。新地图可被 NPC 日程、节日、钓鱼、采集、任务、音乐和旅行共同引用，不再要求本体增加专用坐标分支。
- 为作物、树木、托管动物、动物住所、机器、生产计划、钓鱼、鱼塘、矿井怪物、战斗事件和事务化世界事件补充强类型扩展路径。
- 任意已注册的 Minecraft 原版或附属食物均可通过同步 Data Map 获得星露谷能量、生命、增益和效果，同时保留物品原有的进食行为。
- 将重复的逐口味果汁与果酒资源收敛为可着色的通用饮品模型，并保留旧口味产物身份和品质显示兼容。

#### NPC、商店、节日与进度

- 新增命名空间 NPC Profile、展示、实体解析、生命周期、日程、对话、礼物喜好、友情奖励、社交规则和商店绑定。
- 修复可约会核心 NPC 经新展示 API 投影后导致社交页崩溃的问题。统一 Profile 与旧核心 capability 现在会统一 fallback 和附属提供的 Display 元数据，并将容易被误解为“世俗”的俄语页签改为“关系”。
- 新增可扩展货币、复合成本、库存策略、商品、服务端权威购买准备和幂等事务处理。
- 新增节日地图覆盖、参与者、玩法、活动、奖励、持久会话与 epoch/revision 同步，并补充可扩展进度领域、条件、奖励和生产事件。

#### 多人、客户端降级与诊断

- 新增可选/必需网络能力协商、有界内容快照、旧 revision 拒绝、断线缓存清理和服务端权威客户端视图。
- 缺少翻译时显示可读稳定 ID，缺少肖像或展示资源时不再隐藏玩法条目；客户端快照刷新失败时保留上一份完整 revision。
- 新增扩展诊断、状态检查与维护命令、失败隔离、确定性随机流、有界空间索引和高频系统性能预算。

#### 样例、兼容与验证

- 将独立 Java 附属和数据包样例扩展为贯穿地图、NPC、商店、节日、进度、动物、农场、机器、树木、钓鱼、矿井、战斗和世界事件的纵向样例。
- 新增公共 API 兼容检查、逐类型成熟度复核、原子 reload 与旧状态测试、固定提交的外部附属 canary，以及更严格的运行时 smoke 验证器。
- 使用真实图形客户端连接用户旧档副本专服，完成强制断线、重新连接、能力重新协商、玩家数据重载和五维度正常保存。
- 项目公开版本号更新为 `0.5.3`。

## 0.5.2 - 2026-07-22

### Update Log (English)

#### Dark Talisman And Witch Questline

- Implemented the Wizard's late-game quest chain from the Dark Talisman opening event through Krobus, the Mutant Bug Lair, the Witch's Swamp, the Henchman, Magic Ink and the final magic-building catalogue unlock.
- Added the Mutant Bug Lair and Witch's Swamp as dedicated gameplay areas with their own biome treatment, music, fishing pools, portals, access seals and monster rules. Dark Talisman, Henchman and Magic Ink progression is tracked independently for every player in multiplayer.
- Added the supplied Henchman, magic catalogue and related world assets, source-style quest feedback, per-player one-time rewards and cutscene/camera support for the new events.

#### Wizard Buildings

- Added the Wizard's source-style magical catalogue for obtaining placeable Junimo Hut, Earth Obelisk, Water Obelisk, Desert Obelisk, Island Obelisk and Gold Clock items. Purchases grant the selected item directly instead of entering Robin's construction-placement workflow.
- Implemented model-sized placement, rotation, collision and farm ownership checks for the magical buildings. Buildings can be reclaimed with the appropriate tool, drop exactly one item from any occupied cell and now use building-icon hit and destruction particles across their full footprint.
- Implemented functional obelisk warps and restored the Return Scepter to its original single-purpose farm-return behavior while preserving its animated name, enchantment glint and special tooltip styling.
- Implemented Junimo Hut crop harvesting with worker spawning, source-style movement and return behavior, held-item animations, sounds, item storage and raisin support. Improved three-dimensional navigation and harvesting arrival handling around the hut and crops.
- Implemented the Gold Clock's active/inactive states, live hour and minute hands, source-aligned farm protection and a solid full-box collision volume. Corrected model orientation, UV handling, textures and hand pivots.

#### Farm, Fishing And Runtime Parity

- Reworked daily farm weeds, stones, existing fallen-log spreading, seasonal grass behavior and fence decay toward the original game rules. Active Gold Clocks suppress the relevant debris and decay processes without introducing unsupported debris blocks.
- Hardened farm lifecycle and offline catch-up with ownership-aware occupancy tracking, targeted temporary chunk leases and deterministic crop, tree and sprinkler plans. Added safe cleanup and instrumentation for expensive farm operations.
- Reworked fishing location resolution and source data for regular areas, festivals, mine floors, the Mutant Bug Lair and Witch's Swamp. Fixed stacked duplicate pools, first-catch festival locking, mine rare-fish chances, random catch groups, year/luck conditions and several multiplayer session edge cases.
- Added Data Map compatibility for external Minecraft and third-party foods so configured items retain their original food behavior while applying Stardew energy and health effects inside Stardew dimensions.

#### Administration, Compatibility And Verification

- Added `/stardew perf start|stop|status|reset` for opt-in server performance diagnostics and a persistent action for dismissing the login community announcement. Routine development logging now defaults to INFO.
- Improved synchronized client-content snapshot handling, NPC and cutscene state cleanup, festival/fishing isolation, area protection and several portal, interaction and time-flow edge cases uncovered during the new quest implementation.
- Completed the new Wizard quest and building text across all 12 shipped languages and expanded regression coverage for cutscenes, quest resources, areas, fishing, farm catch-up, performance tracking, external food compatibility, navigation and Gold Clock time display.
- Updated the public mod version to `0.5.2`.

### 更新日志（中文）

#### 黑暗护身符与女巫任务线

- 实装法师后期任务链：从“黑暗护身符”开场事件、科罗布斯与突变虫穴，一直到女巫沼泽、哥布林、魔法墨水和最终解锁魔法建筑目录。
- 将突变虫穴与女巫沼泽接入正式游戏区域，补全专属群系、音乐、钓鱼池、传送、封印与怪物规则。黑暗护身符、哥布林和魔法墨水进度在多人游戏中按玩家独立记录。
- 接入哥布林、魔法目录及相关场景资源，补全原版风格任务反馈、每玩家一次性奖励，以及新事件所需的过场和摄像机支持。

#### 法师建筑

- 新增原版风格的法师魔法建筑目录，可获得并放置祝尼魔屋、土之图腾柱、水之图腾柱、沙漠图腾柱、姜岛图腾柱和黄金时钟。购买后直接获得对应物品，不进入罗宾建造定位流程。
- 为魔法建筑实装按模型尺寸的放置、旋转、碰撞与农场权限校验。现在可用对应工具敲掉并回收，从任意占地格破坏都只掉落一份建筑物品，命中与破坏碎片也会按整座建筑的占地范围和物品图标生成。
- 实装各图腾柱传送，并将传送法杖恢复为原版“返回权杖”的单一返回农场功能，同时保留流光名称、附魔光效与特殊提示框。
- 实装祝尼魔屋自动收割：工作者生成、原版风格行走与返回、手持物动画、音效、物品存储与葡萄干效果均已接入；同时改进小屋和作物周围的三维寻路与到达判定。
- 实装黄金时钟开启/关闭状态、实时时针与分针、原版规则的农场保护，以及一体化箱式碰撞。修正模型朝向、UV、开关贴图与指针枢轴。

#### 农场、钓鱼与运行逻辑对齐

- 按原版规则重做农场每日杂草、石头、现有倒地原木扩散、季节牧草及篱笆腐烂逻辑。开启的黄金时钟会正确拦截对应杂物与腐烂流程，不再引入项目中不存在的杂物方块。
- 通过按农场归属的占用跟踪、定向临时区块租约，以及确定性作物/树木/洒水器计划，加固农场生命周期与离线追赶；同时增加安全清理与高开销农场操作计时。
- 重做普通地点、节日、矿井、突变虫穴和女巫沼泽的钓鱼区域解析与原版数据。修复钓鱼池重复叠加、节日首鱼锁死、矿井稀有鱼概率、随机捕获组、年份/幸运条件及若干多人会话边界问题。
- 新增 Data Map 外部食物兼容：配置后的 Minecraft 原版或第三方食物会保留原有进食逻辑，并在星露谷维度内结算对应能量与生命效果。

#### 管理、兼容与验证

- 新增 `/stardew perf start|stop|status|reset` 指令，用于按需开启服务端性能诊断；登录社区公告增加持久化关闭操作。日常开发日志默认级别改为 INFO。
- 改进客户端内容快照同步、NPC 与过场状态清理、节日/钓鱼隔离、区域保护，以及新任务实装中暴露的若干传送、交互与时间流边界问题。
- 为全部 12 种已发布语言补齐新增法师任务与建筑文本，并扩展过场、任务资源、区域、钓鱼、农场追赶、性能统计、外部食物、寻路与黄金时钟显时的回归验证。
- 项目公开版本号更新为 `0.5.2`。

## 0.5.1fix4 - 2026-07-18

### Update Log (English)

#### Photography Actor Commands

- Added a dedicated, temporary actor system for screenshots and video production. Use `/stardew actor spawn <npc>` (for example, `/stardew actor spawn abigail`) or `/stardew actor list` to discover supported character IDs.
- Added commands to place actors at coordinates, face the camera, rotate them, switch idle/walk animations, select the nearest actor or all actors, and remove or clear actors after filming.
- Added deterministic point-to-point movement with `/stardew actor walk`: actors can walk from A to B at a chosen speed, keep their animation and facing synchronized, stop on command, and finish exactly at the requested destination.
- Photography actors are isolated from real NPCs and do not participate in schedules, dialogue, friendship, shops, saves, collision, or normal AI.

#### Shop Transactions

- Restored the original purchase flow: bought items attach to the cursor and must be placed into an inventory slot manually instead of being inserted automatically.
- Added persistent server-side pending-pickup storage so purchased items remain recoverable across menu closure, reconnects, or a temporarily full inventory without duplicating or losing the transaction.
- Fixed selling so the server validates and removes the exact selected stack and quantity before paying the player. Sell sounds now play only after a confirmed successful sale, and transaction replies are scoped to the correct shop.

#### Menus And JEI

- Fixed JEI overlapping and squeezing the Skills, Social, Collections, Powers, Options, Exit, and other non-item tabs. These pages now reserve the full screen, while JEI remains available in the Inventory and Crafting tabs.
- Updated JEI exclusion bounds dynamically when switching tabs and included the Crafting trash can in the protected layout area.

#### Rewards And World Interactions

- Strengthened the Secret Note 23 reward flow: Bear's Knowledge is now represented by a permanent special item, stays synchronized with the player's reward state, displays its own tooltip and effects, and continues to apply the berry sell-price bonus.
- Added the Old Master Cannoli interaction: each player can offer a Sweet Gem Berry once to receive the Stardrop reward, with persistent claim tracking, feedback effects, and a portal hint.
- Added synchronized physical keepsakes and item tooltips for permanent player powers, including automatic backfilling for existing saves.
- Corrected locked-area rollback at the Secret Woods boundary so players are returned to a safe position without creative or spectator bypasses accidentally weakening the progression gate.

#### Compatibility And Verification

- Updated the affected item resources and all 12 shipped language files.
- Added regression coverage for actor spawning and movement, shop escrow and selling, JEI tab bounds, special-item synchronization, Secret Note 23, Old Master Cannoli, and area access rollback.
- Updated the public mod version to `0.5.1fix4`.

### 更新日志（中文）

#### 摄影演员指令

- 新增专用于截图和视频拍摄的临时演员系统。可使用 `/stardew actor spawn <npc>`（例如 `/stardew actor spawn abigail`）生成角色，也可用 `/stardew actor list` 查看支持的角色 ID。
- 新增坐标放置、面向镜头、旋转、待机/行走动画、选择最近或全部演员，以及拍摄结束后移除或清空演员等指令。
- 新增 `/stardew actor walk` 定点移动：演员可按指定速度从 A 点走到 B 点，自动同步朝向和动画，支持中途停止，并精确停在目标位置。
- 摄影演员与真实 NPC 完全隔离，不参与日程、对话、好感、商店、存档、碰撞或普通 AI 行为。

#### 商店交易

- 恢复原有购买流程：购买后的物品会附着在鼠标指针上，需要玩家手动放入物品栏槽位，不再自动塞入背包。
- 新增服务端持久化的待领取物品暂存；即使关闭商店、重新连接或背包暂时已满，已付款物品仍可安全取回，不会复制或丢失。
- 修复出售逻辑：服务端会先校验并移除被点击槽位中的准确物品与数量，再向玩家付款。出售声音只会在服务端确认成功后播放，交易结果也会限定到正确的商店。

#### 菜单与 JEI

- 修复 JEI 与技能、社交、收藏、能力、选项、退出等非物品页面互相挤压和重叠的问题。这些页面现在会完整占用屏幕，JEI 仅在物品栏与制作页面继续显示。
- 切换标签页时会动态刷新 JEI 排除区域，并将制作页面的垃圾桶纳入布局保护范围。

#### 奖励与世界交互

- 加固秘密纸条 23 的奖励流程：“熊的知识”现在拥有永久特殊物品，会与玩家奖励状态同步，显示专属提示和效果，并继续正确应用浆果售价加成。
- 实装老坎诺利交互：每名玩家可献上一颗宝石甜莓并领取一次星之果实，领取状态会持久保存，同时提供反馈效果与传送门提示。
- 为永久玩家能力补充可同步的实体纪念物品和物品提示，并为已有存档自动补发缺失物品。
- 修正秘密森林边界的未解锁区域回退逻辑，玩家会被送回安全位置，创造或旁观模式也不会意外削弱该进度门槛。

#### 兼容性与验证

- 更新相关物品资源与当前发布的全部 12 种语言。
- 新增演员生成与移动、商店暂存与出售、JEI 标签页边界、特殊物品同步、秘密纸条 23、老坎诺利及区域访问回退的回归测试。
- 项目公开版本号更新为 `0.5.1fix4`。

## 0.5.1fix3 - 2026-07-17

### Update Log (English)

#### Animal Purchase And Management Interfaces

- Rebuilt the animal purchase flow around the original Stardew Valley `PurchaseAnimalsMenu`: extracted standalone source textures, source-proportioned animal sprites, centered scroll labels, responsive 1.5x presentation, original-style hover information, sounds and transitions now replace the previous development UI.
- Added a dedicated Stardew-style building list for selecting a coop or barn. Animal naming now uses a compact, readable prompt with random-name support, while purchase submission and failure results remain server-authoritative.
- Reworked the animal information screen with correctly scaled text, hearts and controls. Moving an animal now opens the same building-list presentation instead of the old world-selection overlay, and all three screens fit consistently across GUI scales.

#### Time, Cutscenes And Daily Settlement

- Moved StardewCraft to its own persistent shared day-time clock, independent from Overworld sleeping, commands and daylight rules. Fractional time multipliers now accumulate precisely, and old saves migrate from their stored Stardew date and time.
- Hardened pause rebasing around sleep, festivals and scripted time jumps. Cutscene skipping can close blocking cutscene dialogue correctly, scripted actors retain their animations, and moving NPCs stop, turn toward the player quickly, then open dialogue.
- Daily settlement now loads only the farm chunks required by crops, trees, sprinklers, animals and buildings, releases only tickets created by StardewCraft, and isolates individual manager failures so one broken subsystem cannot cancel the rest of the new day.
- Fixed farms failing to grow when their owner passes out away from the farm or when relevant chunks are unloaded. Pass-out results are tied to the correct settlement day, and collapsing near a bed on the player’s own farm no longer applies rescue fees or mail.

#### World Data, Furniture And Interaction Safety

- Replaced the prebuilt-region installer with a versioned, hashed manifest and staged atomic replacement. Public-map updates verify every bundled region, delete retired managed regions without touching player farm regions, preserve already-modified installed chunks during normal startup, and include a reproducible setup script.
- Restored dedicated Stardew bed placement and lying behavior while allowing valid wall, bedside-table and chest adjacency. Cushion seating now uses a managed seat entity and matching renderer instead of relying on the previous block-only behavior.
- Disabled the Wizard Tower exit while a farm is still being generated and ensured the completion warp is not blocked by a stale portal cooldown. Several portal bounds, ladder orientation and public interaction checks were tightened.

#### Festivals, Shops And Recovery

- Completed the Secret Note 23 bear-knowledge branch: finding the note starts the source quest, bringing Maple Syrup to the Secret Woods plays the dedicated bear event, unlocks the Bear's Knowledge power, and triples Salmonberry and Blackberry sell prices.
- Unified Fair Star Tokens and Calico Eggs under the festival currency HUD state, with automatic visibility updates when entering or leaving the relevant festival area. Festival winner text is now synchronized as localized components for multiplayer clients.
- Added a server-authoritative Lewis lost-and-found inventory. Uncollected Fair grange-display items return on the following day, notify the farm team and can be reclaimed safely through the existing shop interface.
- Fixed Fair fishing sessions carrying into the minigame, protected festival scenery and non-display tables, improved shop transaction validation and pickup handling, and corrected several menu, quest, notification and festival layout issues.

#### Compatibility And Verification

- Updated all 12 shipped language files for the new animal, lost-and-found, festival and interaction text, and refreshed the affected extracted GUI and entity assets.
- Added regression coverage for the independent clock, pause rebasing, pass-out settlement, temporary farm chunk leases, Community Center client state and the hashed prebuilt-region manifest.
- Updated the public mod version to `0.5.1fix3`.

### 更新日志（中文）

#### 动物购买与管理界面

- 依照星露谷原版 `PurchaseAnimalsMenu` 重做动物购买流程：使用从原版大图截出的独立贴图、原比例动物图标、严格居中的卷轴文字、响应式 1.5 倍显示，以及原版风格的悬浮信息、声音和过渡，替换此前的开发中界面。
- 新增星露谷风格的鸡舍/畜棚列表选择界面。动物命名改为紧凑、清晰的输入提示并支持随机名称；购买提交与失败结果继续由服务端权威校验。
- 重做右键动物的信息界面，统一文字、爱心和按钮比例。改变住所现在打开同一套建筑列表，而不是旧的世界选择覆盖层；三个界面在不同 GUI 缩放下保持一致布局。

#### 时间、过场与每日结算

- 为 StardewCraft 建立独立持久化的共享时间，不再受主世界睡眠、命令和昼夜规则影响；小数时间倍率会精确累计，旧存档会依据已有星露谷日期与时间自动迁移。
- 加固睡眠、节日和脚本跳时期间的暂停重基准。跳过过场会正确关闭阻塞中的过场对话，脚本角色保持动画；移动中的 NPC 会先停止、快速转向玩家，再打开对话。
- 每日结算只按需加载作物、树木、洒水器、动物和建筑所在的农场区块，并且只释放 StardewCraft 自己添加的票据；单个管理器异常不会再中断整个新一天的其余结算。
- 修复玩家在农场外晕倒或相关区块未加载时，农场作物和动物不成长的问题。晕倒结果会绑定到正确的结算日；在自己农场的床附近晕倒不再收取救援费用或发送救援信件。

#### 世界数据、家具与交互安全

- 使用带版本、大小和 SHA-256 的清单重做预生成地图安装器，并通过临时目录进行校验后替换。公共地图更新会验证每个内置区域、删除退役的受管区域且不触碰玩家农场；正常启动不会覆盖已经游玩修改过的区块，同时加入可复现的预生成资源脚本。
- 恢复专用星露谷床的放置与躺卧逻辑，并允许床与有效的墙、床头柜和箱子相邻。坐垫改用受管理的座位实体与专用渲染器，不再只依赖方块本身。
- 农场生成期间禁止通过法师塔出口离开，生成完成后的传送也不会被旧传送门冷却拦截；同时收紧若干传送范围、梯子朝向和公共区域交互检查。

#### 节日、商店与物品找回

- 完成秘密纸条 23 的熊知识流程：发现纸条后会接受原版任务，携带枫糖浆进入秘密森林会播放专用熊事件、解锁“熊的知识”能力，并使美洲大树莓与黑莓售价变为三倍。
- 将星露谷展览会星星币与沙漠节花蛋统一接入节日货币 HUD，并根据玩家是否进入对应节日区域自动显示或隐藏；多人节日获胜文本改为同步可本地化组件。
- 新增服务端权威的刘易斯失物招领。展览会结束后未取回的展台物品会在次日返还、通知整个农场成员，并可通过现有商店界面安全领取。
- 修复普通钓鱼会话残留到展览会小游戏、节日场景和非展台桌子可被误操作的问题；同时加固商店交易与拾取校验，并修正若干菜单、任务、通知和节日布局。

#### 兼容性与验证

- 为新增动物、失物招领、节日和交互文本更新当前发布的全部 12 种语言，并刷新相关独立 GUI 与角色资源。
- 新增独立时钟、暂停重基准、晕倒结算、临时农场区块租约、社区中心客户端状态和带哈希预生成地图清单的回归测试。
- 项目公开版本号更新为 `0.5.1fix3`。

## 0.5.1fix2 - 2026-07-17

### Update Log (English)

#### HUD, Menus And Time Flow

- Rebuilt the V-menu Options entry and HUD editor around live in-game renderers. The main money/time box, energy and health bars, item pickup and text notifications, weapon skills and skill experience can now be dragged and scaled with grid snapping, screen-edge anchoring, persistent positions and one global reset action.
- Repositioned the affected HUD and festival overlays through shared per-element bounds so small windows, high GUI scales and fullscreen layouts keep sensible margins instead of reusing one oversized canvas. Pickup notices and corner text boxes now size themselves from their actual content.
- Improved the Stardew game menu, inventory and crafting interaction paths, including responsive canvas fitting, safer slot mapping and trash behavior, real crafting previews and corrected big-craftable presentation.
- Added synchronized Stardew simulation pause state for menu/non-gameplay screens and multiplayer-aware time progression, including the original-style blinking frozen clock without interfering with black screen fades.
- Fixed cutscene actors sliding or floating by separating clock freezes from world simulation and removing the client-level Minecraft pause override. Scripted fake players now keep their movement animations while the Stardew clock remains frozen.
- Moved delayed gameplay actions onto the pause-aware Stardew simulation timeline and repaired farm creation/loading transitions so progress labels, hand animation and player control remain responsive.
- Kept live auctions, the Night Market Mermaid Show, the warp wheel, fishing and festival minigames outside collective menu pause, and stopped server container state from overriding explicit realtime-screen behavior.

#### JEI And Item Information Overhaul

- Rebuilt JEI integration around the real synchronized data sources for all 13 supported machines, Stardew crafting, cooking, shops, geodes, fish ponds and fishing information. Inputs, fuel, catalysts, trades and outputs are now real JEI slots, including multi-output and dynamic machine behavior.
- Added source-aligned processing information for kegs, preserves jars, fish smokers, dehydrators, seed makers, crystalariums and the remaining supported machines; fixed missing wine, jelly, preserve, smoked-fish and related `R`/`U` navigation.
- Fishing information is now exactly one page per catchable item. Locations, time windows, seasons and weather are merged into that page, duplicate rules no longer create repeated pages, and the opaque “special conditions apply” placeholder was removed.
- Quality and flower-colour variants now share the same recipe lookup identity. Normal, silver, gold and iridium stacks open the same `R`/`U` results, while source-flavoured products such as jelly and roe still retain their meaningful ingredient identity.
- Reworked category visuals with existing Stardew GUI assets, centered partial ingredient grids, compact shop portraits and measured text rows; removed the Minecraft crafting-table identity and decorative red selection frames.
- Expanded server-to-client JEI catalog synchronization and completed the JEI key set across all 12 shipped languages, including special shops, owner-derived shop names, machine labels, conditions and fishing locations.

#### Community Center, Bus And World Parity

- Community Center restoration no longer drops internal multi-block extension pieces such as Broken Safe Boxes or Broken Boilers. Completed Junimo Notes disappear immediately, and finishing every room now restores the remaining central damage and decoration state.
- Bus travel now follows Pam’s selected schedule and physical bus-stop position. A Vault completion by any player unlocks the shared bus schedule, while self-driving is only allowed on valid days when Pam’s chosen schedule does not visit the bus stop.
- Expanded Pam’s bundled schedule data toward the original key and route structure and added an NPC schedule parity audit documenting the remaining project-wide gaps.
- Rotated generated minecart stations to the intended north-south orientation without overwriting player-edited rail layouts during migration.
- Migrated the mountain system totem to `(52, 88, -128)`, made it face south, removed both historical duplicate positions and repaired stale tracker entries.
- Changed the Special Charm reward to the shared object-notification flow instead of presenting it as dialogue spoken by Lewis.

#### Fishing Accuracy

- Replaced cast-power-based fish quality with the original-style clear-water-distance calculation around the bobber, including diagonal shore checks, open-water depth caps and no deep-water credit while casting from water or boats.
- Reworked fish size and quality ordering for targeted bait, initial quality thresholds, stacked Quality Bobbers, perfect catches and the Training Rod’s normal-quality restriction.
- Hardened server-authoritative fishing session and minigame state so water depth, selected catch, completion and quality remain consistent across client/server transitions.

#### Stability, Multiplayer And Interaction Fixes

- Rebuilt managed-animal runtime indexing and chunk recovery so duplicate, invalid or excess managed entities are sanitized without deleting unrelated entities; improved acquisition, synchronization and load recovery around the same stable managed IDs.
- Fixed failed placement beside integrated tree roots, branches and similar multi-block decorations so cancellation preserves the player’s item instead of restoring snapshots after the item has already been consumed.
- Added shared character-name resolution so multiplayer messages prefer the Stardew character name and only fall back to the Minecraft account name for incomplete legacy profiles.
- Tightened payload validation, farm administration, equipment actions, auction flows, player selection and several debug/runtime command paths against stale or invalid client state.
- Added a Scarecrow range preview using the same inclusive circular coverage calculation as crow protection, and expanded shared sprinkler/range rendering support.
- Hardened public-map interaction and farm-area boundaries, including client-visible protection for fixed flower pots and safer handling of decorative/public areas.

#### Compatibility, Data And Verification

- Removed the optional Curios integration and its data/dependency surface; rings and boots continue through StardewCraft’s own complete `ItemStack` equipment storage and migration path.
- Updated JEI to `19.27.0.340`, repaired machine/mining/shape tag coverage, added current item/block shape tags and strengthened automated tag-integrity checks.
- Added broad regression coverage for HUD anchoring, time pause behavior, Pam schedules, fishing depth and quality, JEI recipe semantics, animal recovery, equipment persistence, menu slots, display names, tags and scarecrow coverage.
- Updated the public mod version to `0.5.1fix2`.

### 更新日志（中文）

#### HUD、菜单与时间流逝

- 使用游戏内真实渲染器重做 V 菜单的“选项”入口与 HUD 编辑器。右上角金钱/时间框、能量与生命条、物品拾取与文字提示、武器技能和技能经验现在可以拖动、缩放，并支持网格吸附、屏幕边缘锚定、位置持久化和统一重置。
- 将相关 HUD 与节日覆盖层接入独立组件边界；小窗口、高 GUI 缩放和全屏状态不再共用一个过大的画布。拾取提示与左下角文字框会根据实际内容计算尺寸。
- 改进星露谷游戏菜单、背包和制作交互，包含响应式画布适配、更安全的槽位映射与丢弃逻辑、真实制作预览，以及正确的大型制作物显示。
- 加入服务端同步的星露谷模拟暂停状态，使菜单/非游戏界面与多人时间流逝保持一致；暂停时钟按原版方式闪烁，同时不会干扰黑屏淡入淡出。
- 将时钟冻结与世界模拟分离，并移除客户端层面的 Minecraft 暂停覆盖，修复过场角色直接平移或漂浮的问题；脚本假玩家现在会正常播放移动动画，同时星露谷时钟仍保持冻结。
- 将延迟游戏逻辑迁移到支持暂停的星露谷模拟时间线，并修复农场创建/加载过渡，使创建提示、手部动画与玩家操作不再被时停卡住。
- 实时拍卖、夜市美人鱼演出、传送轮盘、钓鱼与节日小游戏不再触发集体菜单暂停；服务端容器状态也不会再覆盖界面明确声明的实时行为。

#### JEI 与物品信息全面重整

- 使用真实同步数据重建 JEI：覆盖 13 种已支持机器、星露谷制作、烹饪、商店、晶球、鱼塘和钓鱼信息。材料、燃料、催化物、交换物与产物均为真正的 JEI 槽位，并支持多产物和动态机器逻辑。
- 补齐酒桶、腌菜罐、熏鱼机、脱水机、种子制造机、水晶复制机及其余机器的真实加工信息，修复葡萄酒、果酱、腌制品、熏鱼等内容缺少 `R`/`U` 查询的问题。
- 钓鱼信息严格改为每种可钓物品只有一页；地点、时间、季节与天气在同一页合并，重复规则不再生成大量页面，并删除无法说明内容的“需满足特殊条件”。
- 品质与花朵颜色不再拆分配方查询身份。普通、银星、金星和铱星物品会打开相同的 `R`/`U` 结果；果酱、鱼籽等带原材料来源的产物仍保留有意义的来源区分。
- 使用项目已有的星露谷 GUI 资源重排分类界面，按材料数量居中槽位，恢复紧凑商店头像与按行测量的文字布局；移除 MC 工作台语义和无意义的红色选中框。
- 扩展服务端到客户端的 JEI 目录同步，并为当前发布的 12 种语言补齐特殊商店、店主商店名、机器、条件与钓鱼地点等 JEI 文本。

#### 社区中心、巴士与世界一致性

- 社区中心翻新不再掉落 Broken Safe Box、Broken Boiler 等内部多格扩展方块；完成房间后祝尼魔纸条立即消失，完成全部房间后会继续修复中央区域剩余的破损和装饰状态。
- 巴士出行现在检查 Pam 实际选中的日程和她是否已站到巴士站点。任意玩家完成金库都会解锁全局巴士日程；只有 Pam 当天选中的日程根本不经过巴士站时，玩家才可在有效日期自行驾驶。
- 将 Pam 的内置日程补充到更接近原版的 key 与路线结构，并加入 NPC 日程一致性审查文档，记录整个项目仍需处理的差异。
- 将系统生成的矿车站旋转为正确的南北方向；版本迁移不会覆盖玩家之后自行修改的轨道布局。
- 将山区系统图腾迁移至 `(52, 88, -128)` 并朝南，清理两个历史重复点位，同时修复过期的追踪数据。
- 特殊魅力奖励改用共享物品提示，不再伪装成刘易斯对玩家说话。

#### 钓鱼准确性

- 使用浮漂周围的原版式净水距离替代抛竿蓄力计算鱼的品质，包含斜向岸边检测、开放水域深度上限，以及玩家在水中或船上抛竿时不获得深水品质加成。
- 按正确顺序重做鱼尺寸与品质计算，覆盖针对性鱼饵、初始品质阈值、多个品质浮标、完美捕获与训练用鱼竿强制普通品质。
- 加固服务端权威的钓鱼会话和小游戏状态，使水深、选中鱼获、完成状态与品质在客户端/服务端切换中保持一致。

#### 稳定性、多人游戏与交互修复

- 重建受管动物运行时索引与区块恢复流程：重复、无效或超量的受管动物会被安全清理，同时不会误删同区块的其它实体；购买、同步与加载恢复统一使用稳定的受管 ID。
- 修复在树根、树枝等整体多格装饰旁放置失败时物品被吞的问题；现在会在物品消耗前直接取消放置，不再事后恢复方块快照。
- 加入共享角色名解析，多人消息优先显示星露谷角色名；只有资料不完整的旧存档才回退 Minecraft 账号名。
- 加固载荷校验、农场管理、装备操作、拍卖、玩家选择和多项调试/运行时指令，避免旧客户端状态或非法请求影响服务端。
- 为稻草人加入范围预览，并与乌鸦保护使用完全相同的包含边界圆形判定；同时扩展共享洒水器/范围渲染支持。
- 加固公共地图交互与农场边界，包含客户端可见的固定花盆保护，以及更安全的装饰区/公共区域处理。

#### 兼容性、数据与验证

- 移除可选 Curios 集成及其数据和依赖；戒指与靴子继续使用 StardewCraft 自己的完整 `ItemStack` 装备存储与旧存档迁移。
- 将 JEI 更新至 `19.27.0.340`，修复机器、挖掘和形状标签覆盖，加入当前物品/方块形状标签并加强标签完整性自动检查。
- 新增大量回归测试，覆盖 HUD 锚定、时间暂停、Pam 日程、钓鱼深度与品质、JEI 配方语义、动物恢复、装备持久化、菜单槽位、角色名、标签和稻草人范围。
- 项目公开版本号更新为 `0.5.1fix2`。

## 0.5.1fix1 - 2026-07-15

### Update Log (English)

#### Secret Notes And Special Progression

- Completed another source-aligned Secret Note pass: restored natural acquisition for Notes 10, 13, 14 and 20; implemented the temporary Skull Cavern floor-100 Iridium Milk reward, Note 20's Special Charm truck exchange, Note 21's midnight bush event, and the authored buried-treasure and Ornate Necklace interactions.
- Completed the multiplayer-safe Winter Mystery flow with the bus-stop shadow event, player-specific footprints, bush cutscene and Magnifying Glass unlock; Secret Note discovery remains player-specific.
- Fixed Secret Note enumeration in creative/JEI and the player collection page so the registered variants are visible instead of collapsing to a single Note 27 entry.
- Kept intentionally unfinished notes out of natural acquisition and retained continuous in-mod numbering after the intentionally omitted vanilla Note 19.

#### Special Furniture

- Added the dedicated Special Furniture item type with its own tooltip color and decoration-category sorting while excluding it from the Furniture Catalogue.
- Added the Upright Piano, Junimo Plush and Stone Junimo from the authored `tmp` models, with source-aligned names, descriptions, prices, block hardness and appropriate tools.
- Added the Upright Piano to all three Night Market magic-boat inventories for 100,000g.
- Added the source-aligned Note 13 Junimo Plush bush reward during the full displayed 12:00 time slot on day 28, and a multiplayer-safe per-player Stone Junimo reward at the authored map position.

#### Interface, Localization And Rendering

- Improved player-menu profile, skill, mastery, collection and letter layouts, including a smaller Minecraft-skin face portrait, shared text fitting and safe parsing of embedded letter commands.
- Reworked interaction hints into a compact hover-only text treatment with time-based fades while preserving the existing distance-faded world outline.
- Fixed Stardew tool type labels, duplicate tooltip descriptions, several GUI text overflows and multilingual font sizing across the shipped interfaces.
- Updated every language currently shipped by the project: English, German, Spanish, French, Hungarian, Italian, Japanese, Korean, Brazilian Portuguese, Russian, Turkish and Simplified Chinese.

#### Runtime And Asset Fixes

- Improved cutscene cancellation, message commands, precondition handling, event NPC playback and debug tooling used by the newly implemented Secret Note scenes.
- Reworked bookshelf and carpet decoration rendering/placement paths and refreshed affected NPC, festival and GUI assets.
- Restored the Iridium Milk special-item behavior and preserved its special name/type/tooltip presentation.

#### Release

- Updated the public mod version to `0.5.1fix1`.

### 更新日志（中文）

#### 秘密纸条与特殊进度

- 继续按原版源码实装秘密纸条：恢复 10、13、14、20 号纸条自然获取，加入骷髅矿井 100 层的临时铱奶奖励、20 号纸条的特殊魅力货车交换、21 号纸条的午夜灌木事件，以及已确定点位的锄地宝藏和华丽项链流程。
- 完成多人兼容的“冬日谜影”流程，包含巴士站小黑事件、玩家独立脚印、灌木剧情与放大镜解锁；秘密纸条发现状态继续按玩家独立保存。
- 修复创造物品栏、JEI 与玩家收集页的秘密纸条枚举，不再只显示单一的 27 号纸条。
- 尚未实装的纸条继续不会进入自然获取池；原版 19 号纸条按计划省略，Mod 内展示编号保持连续。

#### 特殊家具

- 新增独立的“特殊家具”物品类型、专属 tooltip 颜色与装饰分类排序，同时明确排除在家具目录之外。
- 使用 `tmp` 中的正式模型加入立式钢琴、祝尼魔毛绒玩具和石祝尼魔，并按原版补齐名称、描述、价格、硬度与适用工具。
- 立式钢琴加入夜市三天的魔法船商店，原版价格为 100,000g。
- 加入 13 号纸条对应的祝尼魔毛绒玩具灌木奖励：任意季节 28 日、HUD 显示 12:00 的完整时段可领取；石祝尼魔则在指定地图点位按玩家独立领取，兼容多人游戏。

#### 界面、多语言与渲染

- 改进玩家菜单的档案、技能、精通、收集和信件布局，包含缩小的 Minecraft 皮肤正脸头像、共享文字适配与信件内嵌命令的安全解析。
- 将交互提示调整为简洁的准星悬停文字与基于时间的渐显渐隐，同时保留原有按距离渐显的世界方块选框。
- 修复星露谷农具类型文字、重复描述、多个 GUI 文字溢出与多语言字号问题。
- 更新项目当前发布的全部语言：英语、德语、西班牙语、法语、匈牙利语、意大利语、日语、韩语、巴西葡萄牙语、俄语、土耳其语与简体中文。

#### 运行时与资源修复

- 改进剧情中止、消息命令、前置条件、事件 NPC 播放与调试工具，为本轮秘密纸条剧情提供稳定运行支持。
- 调整书架与地毯装饰的渲染/放置路径，并刷新相关 NPC、节日与 GUI 资源。
- 恢复铱奶特殊物品逻辑，同时保留其特殊名称、类型与 tooltip 表现。

#### 发布

- 项目公开版本号更新为 `0.5.1fix1`。

## 0.5.1 - 2026-07-15

### Update Log (English)

#### Secret Notes And Magnifying Glass

- Added the Magnifying Glass special item and unlock flow, including the source-aligned Winter Mystery bus-stop event, player-specific shadow footprints, bush interaction cutscene, and collection-page integration.
- Added data-driven Secret Notes with continuous in-mod display numbering, creative-inventory variants, source-style text/image presentation, per-player discovery state, and synchronized server/client registries.
- Implemented the currently supported note-linked gameplay: gift-preference reveals, four named trash-can searches for Note 12, the Mermaid Show sequence for Note 15, buried treasure for Notes 16-18, and the Ornate Necklace fishing and delivery flow for Note 25.
- Kept unfinished Notes 10, 13, 14, 20-24 and 26 out of natural acquisition until their gameplay is implemented; original Note 19 remains intentionally omitted and later display numbers close the gap.

#### Player Interface And Localization

- Reworked the player menu collection and skill layouts toward the original game's structure, including a smaller Minecraft-skin face portrait, text fitting fixes, Secret Note entries, read-letter entries, and safe rendering of letter command syntax.
- Rebuilt interaction hints as a compact hover-only overlay with time-based fade animation while retaining the existing distance-faded world outline.
- Fixed Stardew tool type tooltips so translated tool categories no longer expose internal registry IDs or duplicate description lines.
- Expanded language and localized GUI-asset coverage to every language currently shipped by the project: English, German, Spanish, French, Hungarian, Italian, Japanese, Korean, Brazilian Portuguese, Russian, Turkish and Simplified Chinese.

#### 0.5 API Stabilization

- Fixed namespaced addon recipe IDs across shops, unlocks, crafting, cooking and save data, while retaining migration support for existing StardewCraft IDs.
- Unified login and `/reload` client-content synchronization, including replacement of deleted definitions, revision ordering, payload size limits, mail/festival/JEI display snapshots and cache refresh hooks.
- Connected public agriculture and equipment providers to runtime gameplay, preserved full `ItemStack` data in equipment saves and synchronization, and added legacy equipment-save migration.
- Applied active-festival availability conditions consistently, isolated failing dynamic providers, and expanded example addon/data-pack validation and runtime contract tests.

#### Gameplay And Runtime Fixes

- Fixed several shared gameplay consumers exposed by the 0.5 API migration, including crop, fruit-tree, animal, building, equipment, profession, mining, shop, mail and quest paths.
- Improved farm-area resolution, model voxel-shape caching, wild weed models, fishing location data and Spring music resources.

#### Release

- Updated the public mod version to `0.5.1`.

### 更新日志（中文）

#### 秘密纸条与放大镜

- 加入放大镜特殊物品与解锁流程，包含对照原版的“冬日谜团”巴士站事件、玩家独立可见的小黑脚印、灌木互动剧情与收集页接入。
- 加入数据化秘密纸条，支持 Mod 内连续显示编号、创造物品栏全部变体、接近原版的文字/图像展示、玩家独立发现状态与服务端/客户端注册表同步。
- 实装当前支持的纸条关联玩法：喜好揭示、12 号纸条的四个指定垃圾桶、15 号纸条的美人鱼演出顺序、16-18 号纸条的锄地宝藏，以及 25 号纸条的华丽项链钓取与交付。
- 未完成的 10、13、14、20-24 和 26 号纸条在对应玩法实装前不会进入自然获取池；原版 19 号纸条按计划永久省略，后续展示编号自动补位。

#### 玩家界面与多语言

- 按原版结构调整玩家菜单的收集页与技能页，包含缩小的 Minecraft 皮肤正脸头像、文字适配、秘密纸条条目、已读信件条目，以及信件命令语法的安全渲染。
- 将交互提示改为仅准星指向时显示的简洁界面提示，并加入基于时间的渐显渐隐；方块世界选框仍保留原有的距离渐显。
- 修复星露谷工具的类型 tooltip，翻译后不再暴露内部注册 ID，也不再重复显示物品描述。
- 将语言文本与本地化 GUI 资源扩展到项目当前的全部语言：英语、德语、西班牙语、法语、匈牙利语、意大利语、日语、韩语、巴西葡萄牙语、俄语、土耳其语与简体中文。

#### 0.5 API 稳定性修复

- 修复附属 Mod 带命名空间的配方 ID 在商店、解锁、合成、烹饪与存档中丢失命名空间的问题，同时保留现有本体 ID 的迁移兼容。
- 统一登录与 `/reload` 的客户端内容同步，包含已删定义替换、revision 顺序、载荷大小限制、邮件/节日/JEI 展示快照与缓存刷新。
- 将公开农业与装备 Provider 接入实际玩法，在装备存档和同步中保留完整 `ItemStack` 数据，并加入旧装备存档迁移。
- 统一主动节日的可用条件判定，隔离异常的动态 Provider，并扩展示例附属/数据包验证与运行时契约测试。

#### 玩法与运行时修复

- 修复 0.5 API 迁移后暴露的多个共享玩法消费端，涉及作物、果树、动物、建筑、装备、职业、挖矿、商店、邮件与任务。
- 改进农场区域解析、模型体素形状缓存、野草模型、钓鱼地点数据与春季音乐资源。

#### 发布

- 项目公开版本号更新为 `0.5.1`。

## 0.5.0 - 2026-07-14

### Update Log (English)

#### Extensibility Platform

- Added the stable `com.stardew.craft.api.v1` surface and shared namespaced Condition, Action, and Item Query systems so data packs and addon mods can extend existing StardewCraft behavior without patching internal classes.
- Added immutable, versioned and atomic reload snapshots with Codec validation, diagnostics, content hashes and server-to-client synchronization. Invalid candidate data now keeps the last valid runtime snapshot.
- Added synchronized Data Maps and ordered dynamic providers for Stardew item metadata, crops, trees, animals, buildings and equipment, including public handlers for weapon skills, profession effects, mine monsters, festival mechanics and NPC interactions.
- Hardened cutscene state changes with server-authorized event sessions, command manifests, branch locking and replay protection.

#### Quests And Gameplay Progression

- Rebuilt quest loading around Minecraft's `ResourceManager`, namespaced definition IDs and data-pack priority, while retaining migration support for legacy numeric quest IDs and old save data.
- Separated quest definitions from per-player progress, added extensible objective runtimes, shared Condition/Action hooks, data-driven daily quest pools and complete `validate`, `grant`, `complete`, `reset` and `inspect` debug commands.
- Expanded the early quest flow and connected supported deliveries, item removal, rewards, mail, locations and cutscenes through the shared runtime.
- Added the Marnie cave-carrot delivery, Jodi fish-casserole dinner and museum archaeology introduction event flows, plus immediate enter-area trigger evaluation and improved event NPC movement, doors, gravity, cameras and music handling.
- Added the museum lost-book system with world-shared discovery progress, per-player reading state, source-aligned recovery routes and data-driven book text and interaction points.

#### Data-Driven Game Systems

- Migrated 57 built-in static shops and 16 built-in special orders from Java definition tables into the same reloadable public formats available to data packs. Dynamic daily inventories remain runtime providers.
- Opened data-driven definitions for mail, cutscenes, festivals, machines, cooking, crafting, recipe unlocks, fishing treasure, fish ponds, museum rewards, monster-slayer goals, geodes, prize tickets and mine chests.
- Added structured world-loot, artifact-spot, forage-zone, quarry, Skull Cavern reward, mine-theme, location and interior-portal definitions while preserving terrain generation and prebuilt-map movement as explicit Java boundaries.
- Migrated the five mastery reward sets and metadata for all 30 built-in professions, including synchronized client snapshots and public profession effect handlers.
- Routed general selling, shipping, gifting, museum, fish-pond, machine, catalogue, festival-display and tooltip classification through the public item metadata API and extensible item/block tags.

#### Addon Development And Localization

- Added a runnable example data pack and independently buildable example addon covering quests, shops, mail, events, special orders, production, collection, world content and 15 public Provider/Handler APIs.
- Added the complete 0.5 addon and data-pack API guide, source audits, quest ledger and extensibility roadmap.
- Added Russian language support and retained credits for community translation sources; expanded translation auditing to keep supported language files aligned.
- Verified the release with 29 JUnit tests, full classes/JAR builds, the independent addon build, JSON validation, and dedicated-server startup both with and without the example data pack.

#### Release

- Updated the public mod version to `0.5.0`.

### 更新日志（中文）

#### 开放平台与兼容性

- 加入稳定的 `com.stardew.craft.api.v1` 公开接口，以及共享的命名空间 Condition、Action 和 Item Query 系统，让数据包与附属 Mod 无需修改本体内部类即可扩展现有玩法。
- 加入不可变、带版本且原子替换的 reload 快照，包含 Codec 校验、诊断信息、内容哈希与服务端到客户端同步；无效候选数据不再污染当前运行快照。
- 为星露谷物品元数据、作物、树木、动物、建筑与装备加入同步 Data Map 和有序动态 Provider，并开放武器技能、职业效果、矿井怪物、节日机制与 NPC 交互 Handler。
- 通过服务端授权的剧情会话、命令清单、分支锁定与重放保护，改进剧情状态修改的安全性。

#### 任务与游戏流程

- 使用 Minecraft `ResourceManager`、命名空间定义 ID 与数据包优先级重建任务加载，同时保留旧数字任务 ID 和旧存档的迁移兼容。
- 分离任务定义与玩家进度，加入可扩展目标运行时、共享 Condition/Action 钩子、数据化日常委托池，以及完整的 `validate`、`grant`、`complete`、`reset` 和 `inspect` 调试指令。
- 扩展前期任务流程，并将已支持的交付、物品移除、奖励、邮件、地点与剧情接入共享运行时。
- 加入玛妮洞窟萝卜交付、乔迪鱼肉砂锅晚餐与博物馆考古引导剧情，并改为玩家进入区域时立即检查，同时改进剧情 NPC 行走、开门、重力、摄像机与音乐处理。
- 加入博物馆遗失藏书系统，包含世界共享发现进度、玩家独立阅读状态、对照原版的找回途径，以及数据化的书籍正文与交互点。

#### 游戏系统数据化

- 将 57 个本体静态商店与 16 条本体特殊订单从 Java 定义表迁入与数据包共用的可 reload 公开格式；每日动态库存继续由运行时 Provider 负责。
- 开放邮件、剧情、节日、机器、烹饪、合成、配方解锁、钓鱼宝箱、鱼塘、博物馆奖励、杀怪目标、晶球、兑奖券与矿井宝箱的数据化定义。
- 加入结构化世界掉落、蚯蚓点、采集区、采石场、骷髅矿井奖励、矿层主题、地点与室内传送定义；地形生成和预生成地图移动保留为明确的 Java 边界。
- 迁移五系精通奖励和全部 30 个本体职业元数据，包含客户端快照同步和公开职业效果 Handler。
- 将通用的出售、出货、送礼、博物馆、鱼塘、机器、目录、节日展示与 tooltip 分类转入公共物品元数据 API 和可扩展物品/方块标签。

#### 附属开发与本地化

- 加入可直接运行的示例数据包和可独立构建的示例附属，覆盖任务、商店、邮件、剧情、特殊订单、生产、收集、世界内容与 15 类公开 Provider/Handler API。
- 加入完整的 0.5 附属/数据包 API 指南、源码调研、任务总表与开放接口路线图。
- 加入俄语支持并保留社区翻译来源致谢，扩展翻译审计工具以保持已支持语言文件一致。
- 通过 29 项 JUnit 测试、完整 classes/JAR 构建、示例附属独立构建、JSON 校验，以及不带/带示例数据包的专用服务器启动验证本次更新。

#### 发布

- 项目公开版本号更新为 `0.5.0`。

## 0.4.13 - 2026-07-14

### Update Log (English)

#### Night Market

- Added the Winter 15-17 Night Market as a multi-day passive Beach festival, including the confirmed Beach overlay, normal time progression, debug apply support, Beach ocean ambience before opening, Night Market music after 5 PM, and cleanup after the final night.
- Added Famous Painter Lupini with the source-aligned nine-painting three-year rotation, painting furniture assets and icons, 1200g pricing, and the vanilla world/party-shared daily sold state: only one painting is available to the farm each night.
- Added the free daily coffee merchant, 250g farm warper, decoration boat, supported daily magic boat stock, and the Night Market traveling cart with the Year 1 red-cabbage guarantee visit counter updated across all three nights.
- Added the direct-entry 1000g submarine fishing tour using the confirmed entrance, exit and submarine bounds, with the source deep-sea fishing pool and submarine music.
- Added the full 2D Mermaid Show using the original visual and timing sequence, music and effects, clickable clam notes, source password order, delayed pearl reward, and per-player `gotPearl` state.
- Added source-timed Night Market schedule overrides for the 24 currently supported visiting NPCs, using the confirmed Minecraft positions and facings for each night, automatic return to normal schedules, and their original English and Simplified Chinese schedule dialogue.
- Restored vanilla calendar festival markers, animation, lock state, and combined hover text for active festivals, passive festivals, and fishing derbies.

#### Night Market Resources And Runtime

- Added the Night Market Beach schematic, painting models and textures, Mermaid Show screen resources, supported plant/decor shop assets, and the verified Night Market, submarine and Mermaid audio resources.
- Extended shared passive-festival, interaction hint, shop, NPC schedule, fishing-location, music, wall-decoration and farm-warper infrastructure used by the Night Market.
- Fixed passive Night Market time progression, Beach/Night Market music transitions, farm-warper interaction cleanup, deep-sea fishing-area selection, and duplicate managed-animal loading encountered during integration.
- Extended the festival actor-map renderer with source-schedule Night Market point maps for Winter 15, 16 and 17.

#### Release

- Updated the public mod version to `0.4.13`.

### 更新日志（中文）

#### 夜市

- 加入冬 15-17 日多日被动型沙滩夜市，包含已确认的 Beach overlay、正常时间流逝、debug apply、开市前的沙滩海洋环境音、下午 5 点后的夜市音乐，以及最终一夜后的清理。
- 加入著名画家卢皮尼，包含对照源码的九幅画三年轮换、画作家具资源与图标、1200 金价格，以及原版的每日世界/队伍共享售罄状态：每晚整个农场只有一幅可购买画作。
- 加入每日免费咖啡商人、250 金农场传送图腾、饰品商船、已支持的每日魔法商船库存，以及夜市旅行货车；第一年红叶卷心菜保底访问计数会在夜市三天正确递减。
- 使用已确认的入口、出口与潜艇范围加入 1000 金直接入场潜艇垂钓之旅，包含原版深海钓鱼池与潜艇音乐。
- 使用原版画面、时序、音乐与特效加入完整 2D 美人鱼秀，包含可点击的贝壳音符、原版密码顺序、延迟珍珠奖励与玩家独立 `gotPearl` 状态。
- 为当前已支持的 24 名夜市访客加入对照源码到场/离场时间的日程覆盖，使用每晚已确认的 Minecraft 坐标与朝向，支持离场后自动恢复普通日程，并接入原版英文与简体中文日程对话。
- 恢复原版日历中的普通节日、被动节日与钓鱼赛事标记、动画、锁定状态及组合悬停文本。

#### 夜市资源与运行时

- 加入夜市沙滩 schematic、画作模型与贴图、美人鱼秀界面资源、已支持的盆栽/装饰商店资源，以及已核对的夜市、潜艇与美人鱼音频资源。
- 扩展夜市复用的共享被动节日、交互提示、商店、NPC 日程、钓鱼地点、音乐、壁挂装饰与农场传送图腾架构。
- 修复接入期间发现的夜市被动时间流逝、沙滩/夜市音乐切换、农场图腾交互清理、深海钓鱼区域选择，以及受管动物重复加载问题。
- 扩展节日 NPC 点位图工具，可根据原版日程生成冬 15、16、17 日夜市点位图。

#### 发布

- 项目公开版本号更新为 `0.4.13`。

## 0.4.12fix1 - 2026-07-11

### Update Log (English)

- Fixed a dedicated-server startup crash caused by Feast of the Winter Star client UI payloads loading client-only screen classes during network registration.

### 更新日志（中文）

- 修复冬日星盛宴客户端 UI 网络包在注册阶段加载客户端专属界面类，导致专用服务器无法启动的问题。

## 0.4.12 - 2026-07-11

### Update Log (English)

#### Feast of the Winter Star

- Added Winter 25 Feast of the Winter Star as a Year 1 active Town festival, including the confirmed Town overlay, entry/exit boundary flow, time handling, Christmas theme music, debug setup, and restoration of the normal map and NPC schedules.
- Added the Year 1 festival NPC lineup and dialogue routing, Pierre's portrait-free festival shop zone, the supported decoration stock, MoreWalls 19 wallpaper, Carpet 17, and the three vanilla-style daily random stock groups.
- Added deterministic per-player secret-friend and gift-giver assignment, the Winter 18 invitation and Winter 24 reminder letters, year-specific letter-open flags, and the Skills page secret-friend portrait reminder.
- Added the full secret gift exchange flow: direct inventory gift selection, vanilla-aligned gift eligibility, five-times friendship effects without consuming normal weekly gift limits, recipient dialogue, per-giver return gift pools, full-inventory recovery, and multiplayer-isolated state.
- Added the return-gift cutscene using the confirmed player, gift, giver route, and camera points, including source-aligned facing changes, pauses, reactions, gift-box timing, `stoneStep` and `cut` cues, gift reveal, and immediate server-side reward delivery.
- Persisted each player's year-specific gift-given and return-gift-received states through the existing player data system, preventing duplicate gifts/rewards and allowing interrupted exchanges to recover after disconnects or server restarts.

#### Winter Star Resources

- Added the Winter Star Town schematic and registered the Winter Star gift boxes and candy-cane decorations with their blockstates, item models, textures, collision/render counterparts, furniture tags, localization, and creative inventory entries.
- Added the supported Wine and Tea Set reward items and assets, and connected the verified `christmasTheme` and `cut` Wavebank audio resources to the formal sound registry.
- Extended the festival actor-map renderer with a source-map Winter Star Secret Santa point sheet for placement verification.

#### Gameplay and Runtime Fixes

- Added source-aligned shop-door hours, Wednesday closure handling, festival closures, Town Key bypasses, Green Rain exceptions, and extended-hour conditions for the supported Town, Desert, and Joja interiors.
- Made shipping-bin pending contents and overnight settlement ledgers persistent, preserving shipped stacks, profession/book-adjusted prices, availability dates, and offline settlement delivery across logout and server restart.
- Added vanilla-style nearby-NPC reactions to searching trash cans, including dialogue, emotes, chat feedback, friendship loss, and Linus' positive exception.
- Fixed watering-can targeting through crop blocks and multi-block crops, and prevented right-click crop harvesting from consuming watering-can interactions.
- Adjusted the mining-floor HUD around the vanilla offhand slot and reduced routine Joja NPC spawn logging noise.
- Hardened shared active-festival NPC control, overlay restoration, interaction routing, player login/logout handling, and cutscene completion behavior used by the Winter Star integration.

#### Release

- Updated the public mod version to `0.4.12`.

### 更新日志（中文）

#### 冬日星盛宴

- 加入冬 25 日第一年冬日星盛宴主动节日，包含已确认的小镇 overlay、进出包围盒流程、时间处理、圣诞主题音乐、debug 布置，以及节日结束后的地图与 NPC 日程恢复。
- 加入第一年节日 NPC 阵容与对话路由、无头像的皮埃尔节日商店区域、已支持的装饰商品、MoreWalls 19 壁纸、17 号地毯，以及三组接近原版的每日随机商品。
- 加入每名玩家独立且可确定重现的神秘朋友/回礼 NPC 分配，包含冬 18 日邀请信、冬 24 日提醒信、按年份记录的读信 flag，以及技能页右下角的神秘朋友头像提醒。
- 加入完整的神秘礼物交换流程：直接从背包选择礼物、接近原版的礼物合法性、5 倍友谊变化且不占普通每周送礼次数、收礼对话、按回礼 NPC 区分的奖励池、满背包恢复界面，以及多人状态隔离。
- 使用已确认的玩家、礼盒、NPC 路线和摄像机点位加入回礼剧情，包含对照源码的转向、停顿、玩家反应、礼盒出现时机、`stoneStep` / `cut` 音效、礼物揭示，以及同一拍的服务端奖励发放。
- 将每名玩家按年份区分的已送礼/已领取回礼状态写入现有玩家持久化体系，防止重复送礼或重复领奖，并支持断线或服务器重启后继续被中断的交换流程。

#### 冬日星资源

- 加入冬日星小镇 schematic，并注册冬日星礼盒与糖果杖装饰的 blockstate、物品模型、贴图、碰撞/渲染对应模型、家具标签、本地化与创造模式物品栏入口。
- 加入回礼池需要的葡萄酒与茶具物品/资源，并将已核对 Wavebank 的 `christmasTheme` 与 `cut` 音频接入正式声音注册。
- 扩展节日 NPC 点位图生成器，加入基于原版地图的冬日星神秘礼物剧情点位图。

#### 玩法与运行时修复

- 加入对照原版的商店门营业时间、周三休息、节日闭店、小镇钥匙通行、绿雨例外与延长营业时间条件，覆盖已支持的小镇、沙漠和 Joja 室内入口。
- 将出货箱待结算物品与过夜结算账本改为持久化保存，保留出货物品、职业/书籍加成后的价格、可结算日期，并支持退出或服务器重启后补发离线结算。
- 加入搜索垃圾桶时附近 NPC 的原版风格反应，包含对话、表情、聊天反馈、友谊扣除，以及莱纳斯的正向例外。
- 修复水壶透过作物与多格作物时的目标定位，并防止右键作物收获抢占水壶交互。
- 调整矿井楼层 HUD 与原版副手栏的间距，并降低 Joja NPC 常规生成日志噪音。
- 改进冬日星接入使用的共享主动节日 NPC 控制、overlay 恢复、交互路由、玩家登录/退出处理与 cutscene 完成逻辑。

#### 发布

- 项目公开版本号更新为 `0.4.12`。

## 0.4.11 - 2026-07-08

### Update Log (English)

#### SquidFest

- Added Winter 12-13 SquidFest as a passive Beach festival, including date registration, passive start messaging, debug apply support, Beach overlay placement, and Willy's festival schedule override.
- Added SquidFest squid tracking on normal fishing catches, with per-player daily score stats, action-bar progress feedback, reward query flow, and day-specific target thresholds for Winter 12 and Winter 13.
- Added SquidFest reward claiming through Willy's booth, including vanilla-aligned day-specific reward tables, Crabbing Book fallback behavior, per-player daily claim flags, hold-up/item pickup feedback, and multiplayer-safe player state handling.
- Added SquidFest Beach fishing data so normal fishing remains available while festival catches can count toward SquidFest goals.

#### Decorations and Integration

- Added SquidFest promotional poster, SquidFest requirement poster, and Squid Kid painting resources, items, blocks, tags, localization, and catalog integration.
- Added reusable Geo festival decoration block support based on model-derived collision bounds and extension placement, while preserving the Luau totem pole behavior on the shared path.
- Added SquidFest letter background asset support and letter markup parsing for custom letter backgrounds and text color directives.
- Updated the public mod version to `0.4.11`.

### 更新日志（中文）

#### 鱿鱼节

- 加入冬 12-13 鱿鱼节作为沙滩被动节日，覆盖日期注册、被动节日开始提示、调试 apply 支持、沙滩 overlay 放置，以及 Willy 的节日日程覆盖。
- 加入普通钓鱼中的鱿鱼节鱿鱼计数，包含玩家独立的每日分数、action-bar 进度反馈、奖励查询流程，以及冬 12 / 冬 13 不同的每日目标。
- 加入通过 Willy 摊位领取鱿鱼节奖励的流程，包含按原版拆分的两日奖励表、螃蟹秘籍 fallback、玩家独立每日领取 flag、举起物品/拾取提示反馈，以及多人状态隔离。
- 加入鱿鱼节沙滩钓鱼数据，让普通钓鱼保持可用，同时节日期间额外计入鱿鱼节目标。

#### 装饰与集成

- 加入鱿鱼节宣传海报、鱿鱼节需求海报和鱿鱼娃画作资源，接入物品、方块、标签、本地化和目录。
- 加入可复用的 Geo 节日装饰方块支持，基于模型尺寸计算碰撞箱与 extension 放置，同时保留夏威夷宴会图腾柱在共享路径上的行为。
- 加入鱿鱼节信纸背景资源支持，以及自定义信纸背景与文字颜色指令的 letter markup 解析。
- 项目公开版本号更新为 `0.4.11`。

## 0.4.10 - 2026-07-08

### Update Log (English)

#### Festival of Ice

- Added Winter 8 Festival of Ice as an active Cindersap Forest festival, including entry/exit flow, time freeze behavior, forest overlay placement, boundary return handling, festival music, and debug setup hooks.
- Added Festival of Ice NPC placements and dialogue flow, with the shared active-festival NPC actor runtime reused across existing stable festivals.
- Added the Festival of Ice traveling merchant shop, including the available stock supported by current StardewCraft items, decorations, wallpaper, lights, food, and rarecrow resources.
- Added the ice fishing contest flow with Lewis sign-up dialogue, intro/result cutscenes, temporary festival fishing rod handling, fish-only contest catches, HUD timer/fish count, multiplayer scoreboard display, winner handling, repeat-year reward behavior, and cleanup on contest end.
- Added Festival of Ice music/audio wiring, overlay structure resources, and the Winter Star Tree decoration model/item/block integration.

#### Debugging, Cosmetics, and Integration

- Added an in-game point-plan debugging tool for festival placement work, including shift-right-click GUI editing, point capture from player block position/facing, NPC name autocomplete, export/copy, deletion, and unified debug command routing.
- Expanded hat/cosmetic resources and registered Sailor's Cap through the existing hat system for the Festival of Ice fishing reward path.
- Improved active-festival map overlay handling around festival bounds, nearby tree cleanup/restoration, interaction locking, HUD/music state sync, and fishing session compatibility for festival minigames.
- Renamed festival schematic resources to stable English asset names and updated the public mod version to `0.4.10`.

### 更新日志（中文）

#### 冰雪节

- 加入冬 8 冰雪节作为煤矿森林主动节日，覆盖入场/退场、时间冻结、森林 overlay 放置、边界返回、节日音乐和调试布置流程。
- 加入冰雪节 NPC 落点与对话流程，并把现有稳定主动节日统一到共享的节日 NPC actor runtime。
- 加入冰雪节旅行商店，接入当前 StardewCraft 已支持的商品、装饰、墙纸、壁灯、食物和珍奇乌鸦资源。
- 加入冰钓比赛流程：刘易斯报名对话、开场/结算 cutscene、临时节日钓竿、只计数不入包的鱼类捕获、HUD 倒计时/鱼数量、多人 scoreboard、胜负判定、重复年度奖励和赛后清理。
- 加入冰雪节音乐/音效、会场结构资源，以及冬日星树装饰模型/物品/方块接入。

#### 调试、装扮与集成

- 加入用于节日点位制作的游戏内点位方案调试工具，支持 Shift+右键 GUI 编辑、读取玩家整数格坐标和朝向、NPC 名称自动补全、复制导出、删除，并归并到统一调试命令入口。
- 扩展帽子/装扮资源，并通过现有帽子系统注册水手帽，用于冰钓比赛奖励路径。
- 改进主动节日 overlay 边界附近树木清理/复原、交互锁、HUD/音乐同步，以及节日小游戏对钓鱼 session 的兼容。
- 将节日 schematic 资源重命名为稳定英文资源名，并将项目公开版本号更新为 `0.4.10`。

## 0.4.9 - 2026-07-07

### Update Log (English)

#### Spirit's Eve

- Added Fall 27 Spirit's Eve as an active Town festival, including festival entry/exit flow, time freeze behavior, map overlay placement, boundary return handling, festival music, HUD hiding support, and debug setup hooks.
- Added the Spirit's Eve venue layout, Pierre festival shop, NPC placements/routes, festival dialogue access, temporary festival monsters, and festival-only protection/interactions for the maze area.
- Added Spirit's Eve maze reward support with an independent per-player chest claim, Golden Pumpkin reward handling, reward messaging, and a minecart shortcut back from the maze exit.
- Added Spirit's Eve decorations and resources, including the spider statue, jack-o-lantern, passable oak leaves marker block, overlay structure, music, and related sound assets.

#### Items, Cosmetics, and Route Guidance

- Added Golden Pumpkin and Magic Rock Candy as special items with Stardew-style tooltip presentation and vanilla gift taste data.
- Added the Wisp Trail Elixir as a Spirit's Eve-only route guidance consumable that reveals the maze path for a short time, clears near the maze exit, and is sold by Pierre for one Prismatic Shard.
- Added reusable route guidance runtime/client rendering infrastructure and a temporary route editor tool for authoring guided paths.
- Added initial cosmetic hat infrastructure, appearance sync payloads, and starter hat assets for straw hat, earmuffs, and top hat.

#### Fixes and Integration

- Fixed duplicated festival decoration descriptions by relying on the shared Stardew tooltip description handling instead of item-local duplicate desc injection.
- Improved active festival client/HUD behavior so active festival flows can consistently hide the top-right game menu UI.
- Tightened festival boundary return logic so cancelled exit prompts return players to an in-bounds safe point instead of leaving them outside the festival volume.
- Updated the public mod version to `0.4.9`.

### 更新日志（中文）

#### 万灵节

- 加入秋 27 万灵节作为小镇主动节日，覆盖入场/退场、时间冻结、地图 overlay 放置、边界返回、节日音乐、HUD 隐藏支持和调试布置流程。
- 加入万灵节会场布局、皮埃尔节日商店、NPC 落点/路线、节日对话、临时节日怪物，以及迷宫区域的节日限定保护与交互。
- 加入万灵节迷宫奖励流程：每位玩家独立领取宝箱、黄金南瓜奖励、领取提示，以及迷宫终点矿车捷径返回。
- 加入万灵节蜘蛛雕像、南瓜灯、可穿过的橡树树叶？、会场结构、音乐和相关音效资源。

#### 物品、装扮与路径指引

- 加入黄金南瓜和魔法糖冰棍作为特殊物品，包含星露谷式特殊 tooltip 表现和原版礼物喜好数据。
- 加入幽径药水：仅万灵节期间可饮用，可短暂显现万灵节迷宫路径，到达终点附近后自动消失，并在皮埃尔处用 1 个五彩碎片换购。
- 加入可复用的路径指引运行时/客户端渲染基础设施，以及用于绘制路线的临时路径编辑工具。
- 加入初版装扮帽子基础设施、外观同步网络包，以及草帽、护耳、大礼帽等起始帽子资源。

#### 修复与集成

- 修复节日装饰 tooltip 重复描述问题，改为统一依赖通用星露谷描述处理，不再由物品本地重复注入 desc。
- 改进主动节日客户端/HUD 行为，让主动节日流程可以一致隐藏右上角游戏菜单 UI。
- 收紧节日边界返回逻辑，取消离场提示时会把玩家送回包围盒内安全落点，避免停留在节日区域外反复触发提示。
- 项目公开版本号更新为 `0.4.9`。

## 0.4.8 - 2026-07-07

### Update Log (English)

#### Stardew Valley Fair

- Added the Fall 16 Stardew Valley Fair as a full active festival in Town, including festival entry/exit flow, time freeze behavior, music/HUD sync, overlay placement, interaction blocking, and debug-friendly setup hooks.
- Added fairground interaction points for the star token shop, star token purchase stand, fortune teller, fishing game, slingshot game, strength tester, wheel of chance, grill, and grange display judging.
- Added Stardew-style star token handling as festival-only player currency with HUD presentation, purchase flow, shop spending, game rewards, and grange display rewards.
- Added the player grange display flow with a 3x3 display container, per-player displayed items on the fair tables, item eligibility/scoring, Minecraft item scoring extensions, purple shorts handling, Lewis judging flow, and reward/result dialogue.
- Added Lewis' grange judging route across the four display stands, including source-matched stall timing and the return-to-Lewis result handoff.
- Added fair NPC placement/routes and temporary fair animals for the Town venue, with per-festival actor dialogue state for judging and post-judging results.
- Added the fair shop, grill Survival Burger claim behavior, fortune teller dialogue flow, star token purchase flow, and initial fair minigame integrations for fishing, slingshot, strength testing, and wheel betting.

#### Models, Blocks, Items, and Visual Resources

- Added and registered new fair blocks and assets such as the strength tester, wheel of chance, grave stone, grill, and fair overlay structure resources.
- Added new model/resource coverage for furniture, wardrobes, dressers, bedside cabinets, sofas, bushes, weeds, fruit trees, saplings, and additional placed-food displays.
- Expanded cooking and placed-food presentation with more item textures, block models, loot tables, translations, and catalog entries.
- Added fair GUI and HUD assets for star tokens, fair minigames, grange display interaction, fishing results, and Stardew-style object dialogue cleanup.

#### Gameplay, Systems, and Integration

- Added fruit tree runtime support, rendering resources, sapling items, Jade integration, growth management, and related loot/resource data.
- Improved table display rendering and fair table interaction rules so player display tables remain usable while NPC display tables stay protected during the festival.
- Expanded fishing location data and fair fishing session support, including temporary rod handling, actionbar timer/score feedback, and festival-only restrictions.
- Added or updated packet payloads, menu types, client caches, HUD sync, shop flow, dialogue handling, sound registrations, and active festival service hooks needed by the fair.
- Updated the public mod version to `0.4.8`.

### 更新日志（中文）

#### 星露谷展览会

- 加入秋 16 星露谷展览会作为完整主动节日，覆盖小镇入场/退场、时间冻结、音乐/HUD 同步、会场 overlay 放置、交互保护和调试布置流程。
- 加入展览会场交互点：星星币商店、金币购买星星币摊位、占卜、钓鱼游戏、弹弓游戏、测力计、幸运转盘、烤架，以及农庄展览评审。
- 加入展览会限定星星币经济，支持节日期间 HUD 显示、金币购买、商店消费、小游戏奖励和农庄展览奖励。
- 加入玩家农庄展览流程：3x3 展示容器、每个玩家独立的桌面展示物、展示物合法性/算分、Minecraft 物品扩展算分、紫色短裤分支、刘易斯评审流程和奖励/结果对话。
- 加入刘易斯评审四个展示台的移动路线，包含接近原版的停顿时间和回到刘易斯后领取结果的流程。
- 加入展览会 NPC 落点/路线和临时会场动物，并支持评审中与评审后的节日 NPC 对话状态。
- 加入展览会商店、烤架领取救生汉堡、占卜对话、购买星星币，以及钓鱼、弹弓、测力、转盘等初版小游戏接入。

#### 模型、方块、物品与视觉资源

- 加入并注册测力计、幸运转盘、墓石、烤架和展览会会场结构等新节日方块与资源。
- 补充家具、衣柜、梳妆柜、床头柜、沙发、灌木、杂草、果树、树苗和更多可摆放食物的模型/资源覆盖。
- 扩展料理与可摆放食物表现，加入更多物品贴图、方块模型、掉落表、翻译和目录入口。
- 加入星星币、展览会小游戏、农庄展览交互、钓鱼结果和星露谷式物体对话清理相关的 GUI/HUD 资源。

#### 玩法、系统与集成

- 加入果树运行时支持、渲染资源、树苗物品、Jade 集成、生长管理和相关掉落/资源数据。
- 改进桌面展示渲染和展览会桌子交互规则，保证玩家展台可用，同时节日期间保护 NPC 展台不被拿取。
- 扩展钓鱼地点数据和展览会钓鱼会话，支持临时钓竿、actionbar 时间/得分反馈和节日限定使用规则。
- 补充或更新展览会所需的网络包、菜单类型、客户端缓存、HUD 同步、商店流程、对话处理、音效注册和主动节日服务钩子。
- 项目公开版本号更新为 `0.4.8`。

## 0.4.7 - 2026-06-11

### Update Log (English)

#### UI, Dialogue, and Story Flow

- Added a hold-to-skip cutscene control with a top-right HUD indicator, configurable key display, and smooth charge behavior.
- Added a Stardew-style object dialogue/report panel and migrated lightweight prompts such as farm computer output and blocked interaction feedback away from abrupt actionbar-only messages.
- Improved chest and inventory organization support so Stardew-style sorting actions can be wired into the existing menus.
- Expanded special order board UI, quest presentation, related event/cutscene handling, and reward/turn-in flows.
- Added Lewis civic interactions and money-contract flows for shared-money and transfer-style multiplayer utility.

#### Content, Items, and Presentation

- Reworked Stardew item catalog presentation with multi-tab creative inventory organization and shared display ordering for JEI-facing generated stacks.
- Added Popsicle and Fried Chicken & Fries as new cooking dishes, including recipes, unlock paths, translations, item assets, and placeable food presentations.
- Added placeable 3D cooked-food models for the new display pass, covering existing foods such as soups, fish dishes, breakfast foods, pizza, cake, burgers, coffee, and other prepared meals.
- Added rare seed and sweet gem berry content, including crop block/resources, item models, translations, and tags.
- Added treasure totem presentation updates, real icon/sound resources, and related utility sound registrations.

#### Trees, World, and Gameplay Fixes

- Added prefab Stardew tree support with structure resources, placement/registry handling, falling-tree presentation, debug tools, and natural-tree protection logic.
- Restored chopping rewards for natural modern trees, including foraging experience and sap drop behavior while preventing player-placed logs from becoming repeatable XP or sap sources.
- Updated desert galaxy pillar bootstrap behavior so missing pillars can be restored directly instead of relying on brittle version gates.
- Improved forage block/Jade naming, crop model rendering, and Stardew leaf cutout handling while keeping vanilla leaves on the vanilla/optimization-mod path.

#### Systems and Compatibility

- Added auction service, auction UI screens, bidding/join/create payloads, and auction board client state.
- Added farm computer report plumbing and reusable HUD/object dialogue messaging support.
- Expanded packet registration, NPC/event runtime hooks, special-order unlock sync, and interior/portal interaction support.
- Updated prebuilt Stardew Valley region resources and fixed several runtime integration points touched by the new systems.

#### Changes

- Updated the public mod version to `0.4.7`.

### 更新日志（中文）

#### UI、对话与剧情流程

- 加入按住蓄力跳过剧情的控制方式，右上角显示蓄力 HUD，并支持按键显示与平滑蓄力/回退行为。
- 加入接近星露谷风格的物体对话/报告框，并将农场电脑报告、好感门拒绝等轻提示从生硬 actionbar 迁移到可复用面板。
- 改进箱子与背包整理入口，让星露谷式整理功能可以接入现有菜单。
- 扩展特别订单板 UI、任务展示、相关事件/过场处理，以及奖励领取和投递流程。
- 加入刘易斯市政交互与金钱契约流程，支持多人共享金币和金币转让类工具。

#### 内容、物品与展示

- 重做星露谷物品目录展示，加入多标签创造栏组织，并让 JEI 展示栈共用稳定排序逻辑。
- 加入冰棍和炸鸡薯条两道新料理，包含配方、解锁路径、翻译、物品资源和可摆放展示。
- 为本轮料理展示补充大量可摆放 3D 食物模型，覆盖汤、鱼料理、早餐、披萨、蛋糕、汉堡、咖啡等已有料理。
- 加入稀有种子与宝石甜莓内容，包括作物方块/资源、物品模型、翻译和标签。
- 更新宝藏图腾表现，接入真实图标、声音资源和相关工具音效注册。

#### 树木、世界与玩法修复

- 加入预制星露谷树支持，包含结构资源、放置/登记、倒树表现、调试工具和自然树保护逻辑。
- 恢复自然生成现代树砍伐收益，包括采集经验与树液掉落，同时避免玩家放置的原木成为可重复刷经验或树液来源。
- 调整沙漠银河剑柱子恢复逻辑：缺失时直接补放，不再依赖脆弱的版本号门槛。
- 改进采集方块/Jade 命名、作物模型渲染和 Stardew 自定义树叶 cutout 处理，同时让原版树叶保持原版/优化模组路径。

#### 系统与兼容

- 加入竞拍服务、竞拍 UI、出价/加入/创建相关网络包，以及竞拍板客户端状态。
- 加入农场电脑报告链路和可复用 HUD/物体对话提示支持。
- 扩展网络包注册、NPC/事件运行时钩子、特别订单解锁同步和室内/传送门交互支持。
- 更新预生成星露谷区域资源，并修复新系统触及的若干运行时集成点。

#### 变更

- 项目公开版本号更新为 `0.4.7`。

## 0.4.6-fix2 - 2026-06-08

### Update Log (English)

#### Tree and Wood Fixes

- Added Stardew-style stage 0 tree sapling recovery: breaking a newly planted wild sapling with an axe, hoe, or pickaxe now returns the matching tree seed.
- Updated tree tapper validation so modern Stardew trees must keep their generated-tree marker on root, log, and branch parts; rebuilt fake trees no longer count as live generated trees.
- Added migration support so old-save generated modern trees tracked by the wild tree manager can regain live-tree markers when the world advances or a tapper checks the tree.

#### Rendering and Compatibility

- Restored vanilla leaf render handling for Minecraft leaves by removing the global leaves render-type mixin and no longer forcing vanilla leaves into the Stardew cutout layer.
- Kept Stardew tree leaves on their intended cutout presentation without overriding all `#minecraft:leaves` blocks.
- Added missing Jade config localization for the generic utility machine provider, fixing the resource reload failure on game startup.

#### Changes

- Updated the public mod version to `0.4.6-fix2`.

### 更新日志（中文）

#### 树木与木材修复

- 补上星露谷式第 0 阶段树苗回收：刚种下的野树苗被斧头、锄头或十字镐破坏时，会返还对应树种。
- 调整树液采集器判定：现代星露谷树必须保留生成时写入树根、原木和树枝的活树标记；拆掉后再手动摆回的假树不再算作活树。
- 加入旧存档迁移支持：旧存档中已被野树管理器记录的现代生成树，会在日期推进或树液采集器检查时补回活树标记。

#### 渲染与兼容

- 移除全局树叶渲染 mixin，并不再强制原版树叶进入 Stardew cutout 层，让 Minecraft 原版树叶回到原版/优化模组自己的渲染路径。
- 保留 Stardew 自定义树叶所需的 cutout 表现，但不再覆盖所有 `#minecraft:leaves` 方块。
- 补充通用生产设备 Jade provider 的配置翻译，修复进游戏时资源重载失败的问题。

#### 变更

- 项目公开版本号更新为 `0.4.6-fix2`。

## 0.4.6-fix1 - 2026-06-08

### Update Log (English)

#### Tree and Wood Update

- Added the new Stardew tree block set for oak, maple, pine, mahogany, and mystic trees, including root, log, leaves, branch, item model, loot table, and tag resources.
- Replaced the old static tree-preset data path with the new procedural Stardew tree generation flow, including improved footprint handling and legacy tree migration support.
- Updated mystic tree wood textures with the selected muted gray-purple G2 treatment so mystic roots, logs, and branches no longer share the plain mahogany look.

#### Wood Building Blocks

- Added 15 plank variants across the five tree species: normal planks, checkerboard planks, and fish-scale planks.
- Added stairs, slabs, fences, and fence gates for every plank variant, plus log-side stairs and slabs for each tree species.
- Added the new wood building blocks to the Stardew creative tab and Minecraft-compatible plank, wooden stairs, wooden slabs, fence, fence gate, and axe-mining tags.
- Fixed the generated stair blockstates to match vanilla stair rotation data, covering straight, inner, outer, top, and bottom stair shapes correctly.

#### Crafting and Compatibility

- Added vanilla crafting recipes so each new log crafts into four matching planks, and the new planks craft into their building variants.
- Moved generic log-to-wood and stone-to-stone conversion into the Stardew crafting menu with “Any Log” and “Any Stone” ingredient display support.
- Improved Stardew crafting data so tagged ingredients can be consumed correctly and shown with custom display names in the crafting UI and JEI.
- Updated tree and leaf rendering compatibility so Stardew tree leaves use the intended cutout presentation.

#### Changes

- Updated the public mod version to `0.4.6-fix1`.

### 更新日志（中文）

#### 树木与木材更新

- 加入新的星露谷树木方块套件，覆盖橡树、枫树、松树、桃花心木和神秘树的树根、原木、树叶、树枝、物品模型、掉落表和标签资源。
- 将旧的静态树 preset 数据路径替换为新的程序化星露谷树木生成流程，并补上占地处理与旧树迁移支持。
- 按已选的 G2 灰紫方案更新神秘树木质贴图，让神秘树树根、原木和树枝不再直接沿用桃花心木观感。

#### 木制建筑方块

- 加入五个树种共 15 种木板变体：普通木板、棋盘格木板和鱼鳞木板。
- 为每种木板补齐楼梯、台阶、栅栏和栅栏门，并为每个树种加入使用原木侧面贴图的原木楼梯与原木台阶。
- 将新木制建筑方块加入星露谷创造物品栏，并接入 Minecraft 兼容的木板、木楼梯、木台阶、栅栏、栅栏门和斧头挖掘标签。
- 修复生成楼梯方块状态时的旋转表错误，现在直楼梯、内角、外角、上半砖和下半砖形态都对齐原版楼梯数据。

#### 制作与兼容

- 加入原版合成配方：每种新原木可以合成 4 个对应普通木板，新木板可以继续合成对应建筑变体。
- 将通用原木转木材、石头转石头迁移到星露谷制作菜单，并支持“任意原木”和“任意石头”的材料显示。
- 改进星露谷制作数据，让标签材料可以被正确消耗，并能在制作界面和 JEI 中显示自定义材料名称。
- 更新树木和树叶渲染兼容处理，让星露谷树叶按预期使用 cutout 透明表现。

#### 变更

- 项目公开版本号更新为 `0.4.6-fix1`。

## 0.4.6 - 2026-06-02

### Update Log (English)

#### Dance of the Moonlight Jellies

- Added the first playable Dance of the Moonlight Jellies implementation for Summer 28, including Beach-Jellies overlay support, active festival entry and exit handling, time freeze behavior, festival NPC routing, Lewis start confirmation, Pierre's festival shop, and the 24:00 return flow.
- Added the Moonlight Jellies main event presentation with the candle-boat release, synchronized boat and lantern movement, moonlight jelly entities, fade-in jelly visuals, event cleanup, ocean ambience, and the source-verified `moonlightJellies` music cue.
- Added the Summer 28 Demetrius reminder mail and the original-style ending message shown before the event fades out.

#### Content and Presentation

- Added Moonlight Jelly entity resources, renderer support, event music registration, the water lantern decoration, and related models, textures, sounds, cutscene data, language entries, and structure resources.
- Added placeable cooked dish presentation support and supporting block entity/rendering resources for the current food display pass.
- Improved presentation details touched by this pass, including lightning rod rendering, museum/debug display behavior, map decor attachment handling, and related Jade/debug integration polish.

#### Changes

- Updated the public mod version to `0.4.6`.

### 更新日志（中文）

#### 月光水母起舞

- 加入第一轮可玩的夏 28「月光水母起舞」实现，覆盖 `Beach-Jellies` 会场 overlay、主动节日进入与离开、时间冻结、节日 NPC 路由、刘易斯开始确认、皮埃尔节日商店，以及结束后 24:00 回家流程。
- 加入月光水母主事件表现，包括放出烛灯船、船与灯笼同步移动、月光水母实体、渐显式水母视觉、事件清理、海浪环境音乐，以及已按源码索引确认的 `moonlightJellies` 音乐资源。
- 补充夏 28 德米特里厄斯当天提醒邮件，并在主事件 fade out 前显示接近原版语义的结束文案。

#### 内容与表现

- 加入月光水母实体资源、渲染支持、事件音乐注册、水灯笼装饰，以及相关模型、贴图、音频、cutscene、语言和结构资源。
- 加入当前食物展示批次所需的可放置料理表现支持，以及对应方块实体和渲染资源。
- 改进本轮触及的表现细节，包括避雷针渲染、博物馆/调试展示行为、地图装饰贴附处理，以及相关 Jade/调试集成打磨。

#### 变更

- 项目公开版本号更新为 `0.4.6`。

## 0.4.5-fix1 - 2026-05-28

### Update Log (English)

#### Tree Growth and Wild Trees

- Reworked wild tree growth around Stardew-style internal stages and daily growth chances instead of the previous fixed 28-day timer, while keeping the existing two visible sapling blocks as the Minecraft presentation layer.
- Updated Tree Fertilizer so it marks eligible wild saplings as fertilized and boosts their daily growth chance instead of instantly advancing or maturing the tree, with proper feedback for already-fertilized, mature, or invalid targets.
- Improved blocked-tree handling so wild saplings keep their saved stage and can retry growth or maturation when the surrounding space becomes valid again.
- Moved wild-tree seed drops to the tree definition data, including chop, shake, and spread chances, and removed the extra leaf-decay seed drop path so scheduled leaf cleanup does not double-dip rewards.

#### Tooltips, Items, and Parity Fixes

- Expanded Jade wild tree support to show sapling stage, daily growth chance, fertilized growth chance, blocked status, mature tree state, and seed probabilities for mature wild trees.
- Made Maple Syrup, Mystic Syrup, and Sap edible/drinkable with Stardew-style energy and health effects, including Sap's negative energy behavior.
- Fixed Desert Trader parity by removing the non-source Crab Cakes Thursday trade; Thursday now matches the original Magic Rock Candy trade.
- Added English and Simplified Chinese text for the new tree fertilizer feedback and Jade tree tooltip lines.

### 更新日志（中文）

#### 树木生长与野树

- 重做野树生长逻辑：内部改为更接近星露谷的阶段与每日概率推进，不再使用固定 28 天计时；外观仍沿用现有两阶段树苗方块作为 Minecraft 表现层。
- 调整树肥行为：现在会给符合条件的野树苗打上已施肥状态，提高每日成长概率，而不是立即推进阶段或直接催熟；已施肥、已成熟和无效目标都会给出对应提示。
- 改进被阻挡树苗的处理：野树苗会保留已保存的阶段，等周围空间恢复有效后继续尝试成长或成熟。
- 将野树掉种概率改为树种数据驱动，覆盖砍树、摇树和自然扩散概率，并移除树叶定时清理时额外掉种的路径，避免奖励重复结算。

#### 信息显示、物品与对齐修复

- 扩展 Jade 野树信息：现在可显示树苗阶段、每日成长概率、施肥后成长概率、阻挡状态、成熟野树状态，以及成熟树的掉种/扩散概率。
- 枫糖浆、神秘糖浆和树液现在可食用/饮用，并接入星露谷式体力和生命效果，包括树液的负体力效果。
- 修正沙漠骆驼商人对齐问题：移除非源码的周四蟹黄糕兑换，周四兑换现在只保留原版魔法糖冰棍。
- 补充树肥反馈和 Jade 树木提示所需的英文与简体中文文本。

## 0.4.5 - 2026-05-28

### Update Log (English)

#### Headline Features

- Added the first playable Luau implementation for Summer 11, including beach festival entry, active festival session handling, time freeze behavior, festival music, Pierre's festival shop, and end-of-event return flow.
- Added the Luau potluck soup system with held-item contribution prompts, Stardew-style ingredient validation and scoring, multiplayer contribution tracking, Governor reaction branches, and final friendship/reaction feedback.
- Added the Luau main event cutscene flow with Lewis, Marnie, the Governor, festival crowd actors, camera movement, reaction-specific dialogue, music transitions, and event cleanup.

#### Festival Content and Presentation

- Added the Luau beach overlay, soup pot, torches, speaker, totem decor, Governor NPC assets, event music resources, block/item models, textures, blockstates, and localization.
- Added protected Luau map replacement behavior so festival decor is applied and restored without dropping replaced blocks or allowing the unique soup pot to be broken or picked up.
- Added Luau NPC participation, dialogue routing, festival shop registration, Governor display name support, and cutscene actor placement polish.

#### Stability and Shared Festival Fixes

- Refactored active festival confirmations into shared state used by Egg Festival, Flower Dance, and Luau so entry, exit, and start votes behave consistently across active festivals.
- Fixed active festival entry timing and same-day terminal states so players are not offered setup prompts after the venue is actually open or already finished.
- Added festival-day no-rain behavior based on Stardew Valley source behavior and hardened Luau soup interactions so adding food to the pot no longer also starts eating the held item.

#### Changes

- Updated the public mod version to `0.4.5`.

### 更新日志（中文）

#### 重点内容

- 加入第一轮可玩的夏威夷宴会实现，覆盖夏 11 海滩入场、主动节日会话、时间冻结、节日音乐、皮埃尔节日商店，以及节日结束后的回家流程。
- 加入夏威夷宴会百乐餐大锅系统，包括手持物投汤确认、星露谷风格食材判定与评分、多人投料记录、州长反应分支，以及最终好感/结果反馈。
- 加入夏威夷宴会主事件 cutscene 流程，包括刘易斯、玛妮、州长、节日人群演员、镜头移动、分支对白、音乐切换和事件清理。

#### 节日内容与表现

- 加入夏威夷宴会海滩 overlay、大锅、火炬、音响、图腾装饰、州长 NPC 资源、事件音乐、方块/物品模型、贴图、方块状态和本地化。
- 加入受保护的 Luau 地图替换流程，让节日装饰应用和恢复时不会掉落被替换方块，并保证全服唯一的大锅不可破坏、不可拾取。
- 加入 Luau NPC 参与、对白路由、节日商店注册、州长显示名，以及 cutscene 演员站位打磨。

#### 稳定性与通用节日修复

- 将主动节日确认状态抽成通用逻辑，复活节、花舞节和夏威夷宴会共用入场、离场和开始投票状态，减少各节日行为漂移。
- 修复主动节日入场时间和当日终止状态处理，避免会场已经开放或结束时仍弹出错误的搭建中提示。
- 按星露谷源码行为加入节日当天无雨处理，并加固 Luau 投汤交互，避免向汤里投食物时同时触发吃掉手持物。

#### 变更

- 项目公开版本号更新为 `0.4.5`。

## 0.4.4 - 2026-05-28

### Update Log (English)

#### Headline Features

- Added the first playable Trout Derby implementation for the Summer 20-21 passive festival window, including Forest overlay support, Willy schedule/interaction handling, Golden Tag content, Rainbow Trout catch rolls, treasure integration, and booth reward exchange.
- Added Trout Derby presentation support with the project-owned Forest schematic overlay, synchronized item display entities, debug-safe apply/restore behavior, and no-drop bulk block replacement during overlay swaps.
- Added the Lucky Purple Shorts feature pass, including the quest item, special presentation hooks, placeable shorts block, Lewis/Marnie interaction paths, basement handling, and the purple-shorts fishing bobber renderer path.

#### Farming, UI, and Integration

- Added rice shoot crop content and related crop tags, models, textures, and item registration.
- Improved fertilizer client synchronization and Jade integration so crop/farmland fertilizer state can be inspected more consistently.
- Updated NPC model and animation resources touched by the current presentation pass.

#### Festival and Stability Fixes

- Hardened passive festival overlay lifecycle callbacks so passive handlers can respond when overlays start applying, finish applying, start restoring, and finish restoring.
- Fixed Trout Derby Golden Tag eligibility so debug/forced passive festival sessions use the passive festival open state instead of being blocked by the in-game calendar date alone.
- Added missing Jade config localization keys and fixed several festival/debug interaction paths touched by Flower Dance, Desert Festival, and Trout Derby work.

#### Changes

- Updated the public mod version to `0.4.4`.

### 更新日志（中文）

#### 重点内容

- 加入第一轮可玩的鳟鱼大赛实现，覆盖夏 20-21 被动节日窗口、森林 overlay、威利日程与交互、黄金标签物品、虹鳟鱼捕获掉落、宝箱整合，以及摊位兑换奖励。
- 加入鳟鱼大赛表现层支持，包括项目内正式保存的森林 schematic overlay、三个展示实体同步安装/清理、调试 apply/restore 兼容，以及 overlay 批量替换时禁止掉落物品。
- 加入刘易斯紫色短裤功能批次，包括任务物品、特殊表现钩子、可放置短裤方块、刘易斯/玛妮相关交互、地窖处理，以及紫色短裤鱼漂渲染路径。

#### 农业、界面与集成

- 加入稻苗作物内容，以及对应作物标签、模型、贴图和物品注册。
- 改进肥料客户端同步与 Jade 集成，让作物/耕地肥料状态能更稳定地被查看。
- 更新本轮表现层工作触及的 NPC 模型和动画资源。

#### 节日与稳定性修复

- 加固被动节日 overlay 生命周期回调，让 passive handler 能响应 overlay 开始应用、应用完成、开始恢复和恢复完成。
- 修复鳟鱼大赛黄金标签判定：调试/强制开启的被动节日会使用节日 open 状态，不再被游戏内日期单独挡掉。
- 补齐 Jade 配置本地化键，并修复花舞节、沙漠节和鳟鱼大赛本轮触及的若干节日/调试交互路径。

#### 变更

- 项目公开版本号更新为 `0.4.4`。

## 0.4.3 - 2026-05-26

### Update Log (English)

#### Headline Features

- Added the first active Flower Dance implementation pass for Spring 24, including festival entry, time freeze behavior, HUD hiding, the Forest-FlowerFestival overlay, festival music, Pierre's event shop, and end-of-event return handling.
- Added Flower Dance NPC participation systems with confirmed venue positions, festival dialogue routing, dance partner invitations, friendship threshold checks, successful invitation friendship rewards, player-player dance invitations, and occupied-partner rejection handling.
- Added the first Flower Dance main dance cutscene flow, including Lewis start confirmation, selected dance partners, client-side dancer/audience actors, camera setup, hidden real-NPC suppression, and festival-specific cutscene assets.

#### Festival Architecture

- Added a shared active festival handler layer so active festivals can centralize entry, main-event state, NPC interaction locks, Pierre festival shops, and future free-stage exit behavior.
- Added festival NPC control hooks so central NPC movement yields to active festival actors instead of overwriting festival positions and routes.
- Expanded festival network payload coverage for Flower Dance NPC invites, player invites, player ask prompts, and cutscene synchronization.

#### Content, Polish, and Planning

- Added Flower Dance decor blocks, block entities, models, textures, structure data, music resources, and the main cutscene event definition.
- Improved Egg Festival runtime support touched by the shared active-festival flow, including festival lifecycle handling and interaction consistency.
- Added and updated planning/source-ledger documents for Flower Dance, active festival architecture, festival requirements, story/event migration, mastery, prize ticket, and related implementation tracks.

#### Changes

- Updated the public mod version to `0.4.3`.

### 更新日志（中文）

#### 重点内容

- 加入第一轮主动花舞节实现，覆盖春 24 入场、时间冻结、HUD 隐藏、`Forest-FlowerFestival` 会场覆盖、节日音乐、皮埃尔节日商店，以及节日结束后的回家流程。
- 加入花舞节 NPC 参与系统，包括已确认会场站位、节日对白路由、NPC 舞伴邀请、好感阈值判断、邀请成功后的好感奖励、玩家互邀，以及舞伴已被占用时的拒绝处理。
- 加入花舞节主舞 cutscene 首版流程，包括刘易斯开始确认、已选择舞伴入场、客户端舞者/观众演员、镜头设置、真实 NPC 隐藏与阴影抑制，以及花舞节专用 cutscene 资源。

#### 节日架构

- 新增主动节日通用 handler 层，用于集中处理节日入场、主事件状态、NPC 交互锁、皮埃尔节日商店，以及后续自由阶段离场逻辑。
- 新增节日 NPC 控制钩子，让中央 NPC 移动系统在主动节日期间让位给节日演员，避免覆盖节日站位和路线。
- 扩展花舞节网络包，支持 NPC 邀舞、玩家互邀、玩家邀请确认和 cutscene 状态同步。

#### 内容、打磨与规划

- 新增花舞节装饰方块、方块实体、模型、贴图、结构数据、音乐资源和主舞 cutscene 事件定义。
- 改进被主动节日流程触及的复活节运行逻辑，包括节日生命周期和交互一致性。
- 新增并更新花舞节、主动节日架构、节日需求、剧情/事件迁移、精通、兑奖券等实现规划和源码对照文档。

#### 变更

- 项目公开版本号更新为 `0.4.3`。

## 0.4.2 - 2026-05-25

### Update Log (English)

#### Headline Features

- Added the first broad Desert Festival implementation pass for the Spring 15-17 festival window, including passive festival activation, desert map makeover behavior, Calico Egg economy support, NPC visit handling, and festival-specific shops/interactions.
- Added Desert Festival race systems and Stardew-style race UI flow, including room lists, live race screens, snapshot/watch views, single-bet handling, state synchronization, and festival race network payloads.
- Added Desert Festival Skull Cavern support with Calico Egg stone content, mine HUD synchronization, Marlon challenge/rating menus, challenge progress persistence, egg reward handling, and festival-specific pass-out penalties.

#### Desert Festival Content

- Added Desert Festival vendor coverage, including the Calico Egg shop, rotating villager vendor shops, Shady Guy UI, festival food/dish registration, desert cook dish items, and related item models/localization.
- Added new festival items and blocks such as Calico Eggs, Calico Egg stones, Calico statues, star plaques, prize tickets, the prize ticket machine, and desert festival reward/utility models.
- Added festival-specific NPC and route data used by the desert venue, along with portal trigger/Jade support for inspecting location triggers during map interaction work.

#### Gameplay and Stability Fixes

- Reworked farm join approval so farm owners receive an in-game confirmation dialog instead of relying on permission-sensitive chat commands, with queued handling for multiple pending requests.
- Fixed flower crop growth/Jade behavior by separating decorative placed flowers from planted crops, so planted flowers can grow and show progress while decorative mature flowers stay static.
- Tuned bomb mining behavior for the 3D Minecraft environment, including smaller effective bomb ranges, reduced bomb-ladder odds from destroyed rocks, and a higher normal-bomb crafting cost.
- Improved mine ladder highlighting, mine exit/menu behavior, NPC leash protection, Joja Community Center lock messaging, lightning rod model presentation, Bookseller trade direction, and several multiplayer/client presentation paths touched during this pass.

#### Changes

- Updated the public mod version to `0.4.2`.

### 更新日志（中文）

#### 重点内容

- 加入第一轮较完整的沙漠节实现，覆盖春 15-17 的被动节日开启、沙漠地图改造、印花蛋经济、NPC 到访处理，以及节日期间专用商店与交互。
- 加入沙漠节赛跑系统和星露谷风格赛跑 UI 流程，包括房间列表、实时比赛界面、快照/观赛界面、单次下注、状态同步和对应网络包。
- 加入沙漠节骷髅洞支持，包括印花蛋石头、矿洞 HUD 同步、马龙挑战/评分菜单、挑战进度持久化、印花蛋奖励和节日期间昏倒惩罚。

#### 沙漠节内容

- 补充沙漠节商店覆盖：印花蛋商店、轮换村民摊位、神秘商人界面、节日料理/菜品注册、沙漠节料理物品，以及相关物品模型与本地化。
- 新增印花蛋、印花蛋石头、印花雕像、星星牌、兑奖券、兑奖机等节日物品/方块和奖励/功能模型。
- 加入沙漠会场所需的 NPC 与路线数据，并补充传送触发器/Jade 支持，方便地图交互调试和位置触发查看。

#### 玩法与稳定性修复

- 将加入农场审批改为农场主收到游戏内确认弹窗，不再依赖受权限组影响的聊天命令，并支持多个待处理申请排队显示。
- 修复花类作物生长和 Jade 信息：区分“装饰用成熟花”和“播种后的花苗”，让花苗能正常生长并显示进度，装饰花保持静态。
- 针对 Minecraft 3D 环境调整炸弹挖矿：缩小有效爆炸半径、降低炸掉石头出梯子的概率，并上调普通炸弹制作成本。
- 改进矿井梯子高亮、矿井离开/菜单行为、NPC 防拴绳、Joja 路线社区中心上锁提示、避雷针模型显示、书摊兑换方向，以及本轮触及的若干联机和客户端表现路径。

#### 变更

- 项目公开版本号更新为 `0.4.2`。

## 0.4.1 - 2026-05-23

### Update Log (English)

#### Headline Features

- Added the first full book-system integration pass, including Stardew book definitions, book items, reading flow, persistent read stats, repeat-read XP rules, and the project-specific Animal Catalogue behavior.
- Added the Bookseller NPC at the Stardew Valley town location with scheduled appearance days, buy/trade menus, no-portrait shop presentation, morning in-town notice, and fixed-position spawning.
- Added a Stardew-style reading presentation using Minecraft's enchanting-table book model as the 3D page-turning carrier, with imported `book_read` audio and rainbow star finish effects.

#### Book Effects and Sources

- Hooked the retained permanent book powers into gameplay, including movement, horse speed, bomb damage reduction, defense, trash-can odds, artifact value, Marlon recovery cost, wild seeds, woodcutting, diamond drops, crab pots, roe treasure, friendship gains, void monster drops, mystery-box odds, and grass slowdown behavior.
- Added shop and acquisition coverage for the currently available systems: Marnie Animal Catalogue, Dwarf Bombs book, Bookseller stock/trades, tree chopping, fishing treasure, monster drops, artifact spots, and Mystery Box book drops.
- Updated Bookseller stock handling so main shop entries are daily per-player limited while trade entries remain repeatable; mapped currently missing trade items to available project items where requested.

#### Polish, Fixes, and Planning

- Fixed book reading settlement so right-click reading now completes effects/consumption instead of only playing the visual, and applied the same timed reading path to the Dwarvish Translation Guide.
- Restored the default Stardew item tooltip price and stacked total-price lines independently of the removed Price Catalogue book.
- Fixed Bookseller shop portrait behavior and cutscene return-position handling touched during the book-system pass.
- Added detailed book-system planning and source-ledger documents, including TODO notes for deferred Golden Walnuts, gift boxes, Prize Ticket, Raccoon, SquidFest, VolcanoShop, DesertFestival, and formal Well Read advancement work.

#### Changes

- Updated the public mod version to `0.4.1`.

### 更新日志（中文）

#### 重点内容

- 加入第一轮完整书籍系统接入，包括星露谷书籍定义、书籍物品、阅读流程、已读统计持久化、重复阅读经验规则，以及本项目专属的动物目录书行为。
- 加入固定位置书摊老板 NPC，支持按季节日历出没、买书/换书菜单、无头像商店展示、早晨到访提示和固定点生成。
- 加入星露谷风格读书表现：使用 Minecraft 附魔台书模型作为 3D 翻页载体，并接入原版 `book_read` 音效和彩虹爆星收尾特效。

#### 书本效果与来源

- 将保留的永久书本能力接入实际玩法，包括移速、骑马速度、炸弹减伤、防御、垃圾桶概率、古物售价、马龙找回费用、野生种子、伐木、钻石掉落、蟹笼、鱼籽宝箱、友谊增长、虚空怪物掉落、神秘盒概率和草地减速行为。
- 补齐当前已有系统能承载的来源：玛妮动物目录、矮人炸弹书、书摊库存/兑换、砍树、钓鱼宝箱、怪物掉落、远古斑点和神秘盒书本掉落。
- 调整书摊库存逻辑：主商店条目按每日每玩家限购，兑换商店保持可重复兑换；按本项目现有物品对缺失兑换物做映射。

#### 打磨、修复与规划

- 修复书籍右键阅读只播放动画不结算的问题，现在会正确触发效果与消耗；矮人语手册也复用同一套定时阅读结算路径。
- 恢复项目默认的星露谷物品售价与堆叠总价 tooltip，不再受已移除的价格目录书影响。
- 修复书摊商店误显示头像的问题，并修正本轮书籍接入过程中触及的 cutscene 结束回原位逻辑。
- 新增书籍系统详细规划与源码锁定表，记录后续 TODO：Golden Walnuts 条件、一次性礼盒、兑奖券、浣熊、鱿鱼节、火山商店、沙漠节和正式 Well Read advancement。

#### 变更

- 项目公开版本号更新为 `0.4.1`。

## 0.4.0 - 2026-05-21

### Update Log (English)

#### Headline Features

- Added the first active-festival implementation, centered on the Spring 13 Egg Festival with map overlay activation, Pierre's festival shop, festival entry/exit handling, NPC venue takeover, main-event cutscenes, egg hunt scoring, winner resolution, and return-home flow.
- Integrated Egg Festival story flow with the existing cutscene/event runtime instead of using a separate festival-only timeline, including fade timing, actor staging, camera control, spectator handling, multiplayer actor placement, and dynamic winner dialogue.
- Added multiplayer-aware Egg Festival actor presentation so cutscene player actors can use sorted participant slots, real player UUIDs, player skins, slim/wide model selection, and copied equipment.

#### Festival, Time, and Map Behavior

- Added festival map overlay state handling for the Egg Festival venue and synchronized NPC runtime behavior with the overlay lifecycle.
- Added Egg Festival time-freeze behavior so the venue holds the festival sky/time at 9:00 while participants are inside, then advances to the festival end time when the event finishes.
- Fixed Egg Festival entry checks so the venue opens from the real 9:00 to 14:00 festival window and does not stay blocked by a stale same-day closed session during testing.
- Restored the original setup/start messaging path for Spring 13, including the setup warning before 9:00 and the festival-start broadcast at 9:00.

#### NPCs, Cutscenes, and Interaction Polish

- Added Egg Festival NPC actor control for free-stage placement, main-event lineup, hunt-stage behavior, award-stage staging, temporary non-contestant removal, and spawn suppression during the contest.
- Added Lewis start-contest confirmation so clicking Lewis prompts the original ready question before the main Egg Festival cutscene starts.
- Matched the original NPC fallback winner branch: when no player reaches the egg threshold, Abigail wins, Vincent reacts, Abigail walks up for the prize, and then returns to the lineup.
- Improved cutscene player/NPC visuals around black fades and award movement so real-stage transitions do not leak on screen and award winners face the expected direction.

#### UI, Audio, Rewards, and Localization

- Added Egg Festival HUD, actionbar timer/count display, scoreboard scoring, whistle/timer/coin/music feedback, and localized festival dialogue and system messages.
- Added temporary player-facing prize text noting that prize items are not hooked up in this version yet.
- Expanded English and Simplified Chinese localization for the new festival flow, including setup, entry, hunt, result, and award text.

#### Changes

- Updated the public mod version to `0.4.0`.

### 更新日志（中文）

#### 重点内容

- 加入第一版主动节日实现，核心为春 13 蛋蛋节：包含节日地图 overlay、皮埃尔节日商店、进入/离开处理、NPC 会场接管、主事件剧情、寻蛋计分、胜者判定和结束回家流程。
- 蛋蛋节剧情流程已接入现有 cutscene/event 运行时，不再使用独立节日时间轴；支持黑屏时机、演员站位、镜头控制、旁观者处理、多人演员排位和动态获胜对白。
- 多人 cutscene 玩家演员现在会按排序后的参赛槽位同步真实玩家 UUID，并使用对应玩家皮肤、粗/细手臂模型和装备外观。

#### 节日、时间与地图行为

- 加入蛋蛋节会场地图 overlay 状态处理，并让 NPC 运行时随 overlay 生命周期进入或恢复节日状态。
- 加入蛋蛋节时间冻结：玩家在会场内时，节日天空/时间固定在 9:00；节日结束后推进到原版结束时间。
- 修复蛋蛋节入口判断：会场现在按真实 9:00 到 14:00 时间窗开放，不会在同日测试时被旧的 closed session 一直挡在“布置中”。
- 补回春 13 原版风格的布置中提示与 9:00 节日开始广播。

#### NPC、剧情与交互打磨

- 加入蛋蛋节 NPC actor 控制，包括自由阶段站位、主事件队列、寻蛋阶段行为、领奖阶段站位、非参赛 NPC 临时移除和比赛期间生成抑制。
- 点击刘易斯开始比赛时现在会先弹出原版 ready 确认，不再一点击就直接进入主剧情。
- 对齐原版 NPC fallback 获胜分支：玩家未达到彩蛋阈值时由阿比盖尔获胜，文森特做朝向反应，阿比盖尔上前领奖后返回队列。
- 修正 cutscene 黑屏前后的真实站位切换和领奖走向，避免穿帮，并让领奖者朝向符合预期。

#### UI、音频、奖励与本地化

- 加入蛋蛋节 HUD、actionbar 计时/彩蛋数、scoreboard 计分、哨声/倒计时/金币/音乐反馈，以及节日对白和系统提示。
- 玩家获胜领奖对白暂时标注“本版本暂时未接入奖励”，避免误以为已经发放草帽或兑奖券。
- 扩展蛋蛋节相关英文和简体中文文本，包括布置、进入、寻蛋、结果和领奖内容。

#### 变更

- 项目公开版本号更新为 `0.4.0`。

## 0.3.10-fix1 - 2026-05-20

### Update Log (English)

#### Fixes

- Fixed Stardew Valley pregen upgrades by synchronizing the region manifest with the bundled region files and bumping the pregen version, allowing existing saves to reinstall the updated map data.
- Added Secret Woods access handling for existing saves, including per-player unlocked entrance visibility and collision behavior after clearing the hollow log.
- Reworked the locked Secret Woods boundary so blocked players are pushed back with an actionbar warning instead of being repeatedly teleported and camera-locked.
- Restored reliable Secret Woods resource-clump chopping by deferring custom clump removal until after the canceled vanilla break event finishes processing.
- Changed Secret Woods slime refreshing to run lazily when an unlocked player actually enters the loaded Secret Woods area, instead of trying to spawn entities during farm wake-up while the area may be unloaded.

#### Changes

- Updated the public mod version to `0.3.10-fix1`.

### 更新日志（中文）

#### 修复

- 修复星露谷预生成地图升级：同步 region manifest 与实际打包的 region 文件，并提升 pregen 版本，让老存档能重新安装更新后的地图数据。
- 补上秘密森林入口的老档兼容逻辑，包括砍开空心木桩后的玩家独立入口可见性与碰撞状态。
- 重做未解锁秘密森林时的边界阻挡：现在只会 actionbar 提示并把玩家推回入口外，不再反复传送导致视角/移动被锁住。
- 修复秘密森林资源簇砍伐不稳定的问题：自定义资源簇移除延后一 tick 执行，避免被取消的原版破坏事件同步复原。
- 调整秘密森林史莱姆刷新时机：改为已解锁玩家实际进入已加载的秘密森林区域时按天懒刷新，不再在农场睡醒结算时尝试生成远处实体。

#### 变更

- 项目公开版本号更新为 `0.3.10-fix1`。

## 0.3.10 - 2026-05-19

### Update Log (English)

#### Headline Features

- Added the first mastery-system pass, including mastery data, rewards, menu entry points, mastery blocks, mastery statues, and supporting sync payloads.
- Added late-game forge and equipment foundations, including the mini forge, anvil/heavy furnace block entities, weapon forge data, combined rings, trinket items, and enchantment guard logic.
- Added new companion/trinket presentation work for prismatic butterflies, fairy companions, frog/parrot/fairy-style trinkets, Galaxy Soul handling, and related client effects.

#### Combat, Tools, and Player Progression

- Expanded weapon stats, tooltips, cooldown handling, combat events, equipment sync, ring effects, and Curios integration paths.
- Improved hoe, watering can, scythe, axe, pickaxe, pan, fishing rod, mining, forage, artifact spot, and skull-cavern reward behavior touched by the progression update.
- Added or refined player-data fields and sync coverage for mastery, equipment, trinkets, forging, progression hints, and related UI state.

#### Furniture, Models, and Interaction Polish

- Rebuilt oak, spruce, and birch table models around the lower 14/16-block tabletop height, with full per-connection top-edge textures instead of rotated texture reuse.
- Adjusted table display-item placement, table collision/selection shapes, tablecloth height, and table leg/top model composition to match the new table geometry.
- Replaced oak, spruce, and birch chair models and textures, and raised their sitting height to 9/16-block so seating aligns with the updated models.
- Added or updated furniture, mastery, forge, statue, forage grape, and item model resources used by the new release content.

#### UI, Menus, Audio, and Assets

- Expanded common GUI texture helpers and continued Stardew-style menu scaling/asset normalization across gameplay screens and tooltip components.
- Added mini-forge and mastery-related client screens, renderers, item models, GUI resources, and localized text.
- Added new sound assets and sound registrations for forge, mastery, combat, tool, and utility feedback.

#### Fixes and Behavior Cleanup

- Improved cutscene locking/tracking, NPC spawn/runtime handling, mail behavior, mine drops/spawns, farm/interior protection, pass-out flow, and time/event bookkeeping touched by the release pass.
- Refined crop, bush, flower placement, sunflower, forage, berry, hot-spring visual, desert artifact spot, and utility block behaviors.
- Updated the public mod version to `0.3.10`.

### 更新日志（中文）

#### 重点内容

- 加入第一轮精通系统，包括精通数据、奖励、菜单入口、精通方块、精通雕像以及对应的同步网络包。
- 加入后期锻造与装备系统基础，包括迷你锻造台、铁砧/重型熔炉方块实体、武器锻造数据、合成戒指、饰品物品和附魔保护逻辑。
- 补充棱彩蝴蝶、仙灵伙伴、青蛙/鹦鹉/仙灵类饰品、银河之魂以及相关客户端特效的表现基础。

#### 战斗、工具与玩家成长

- 扩展武器属性、tooltip、冷却、战斗事件、装备同步、戒指效果和 Curios 兼容路径。
- 改进锄头、喷壶、镰刀、斧头、镐子、淘盘、钓竿、采矿、采集物、蚯蚓点和骷髅洞奖励等与成长线相关的行为。
- 补充玩家数据字段与同步范围，用于精通、装备、饰品、锻造、进度提示和相关 UI 状态。

#### 家具、模型与交互打磨

- 重做橡木、杉木、桦木桌模型，使桌面高度统一为 14/16 格，并为所有连接形态接入独立顶面边缘贴图，不再旋转复用材质。
- 调整桌上物品显示高度、桌子碰撞/选择形状、桌布高度以及桌腿/桌面模型组合，使其匹配新的桌子几何。
- 替换橡木椅、杉木椅、桦木椅模型和贴图，并将坐下高度提高到 9/16 格，让坐姿贴合新模型。
- 新增或更新本次内容需要的家具、精通、锻造、雕像、野葡萄和物品模型资源。

#### UI、菜单、音频与资源

- 扩展通用 GUI 贴图 helper，并继续推进星露谷风格菜单缩放和资源规范化。
- 加入迷你锻造、精通相关客户端界面、渲染器、物品模型、GUI 资源和本地化文本。
- 新增锻造、精通、战斗、工具和通用反馈所需的声音资源与声音注册。

#### 修复与行为清理

- 改进剧情锁定/追踪、NPC 生成与运行时、邮件、矿井掉落/生成、农场与室内保护、昏倒流程和时间/事件记录等路径。
- 调整作物、灌木、花卉放置、向日葵、采集物、浆果、温泉视觉、沙漠蚯蚓点和工具方块行为。
- 项目公开版本号更新为 `0.3.10`。

## 0.3.9fix2 - 2026-05-17

### Update Log (English)

#### Fixes

- Tightened Stardew Valley social-page parity for NPCs, including Krobus visibility, unknown-name display, gift eligibility, and Introductions quest filtering.
- Added the original Krobus mugshot crop to the social UI and wired the same mugshot into the Xaero Minimap NPC icon set.
- Corrected Marnie's animal-shop counter route point and made NPCs finish walking naturally to route-point centers instead of relying on a final snap.
- Prevented ore-pan sparkle points and fish splash bubbles from spawning in hot spring, farm, and sewer areas, and cleaned up existing invalid water-feature points when encountered.
- Cleared remaining workspace diagnostics by aligning Bush block-entity non-null annotations, removing unused spawn helper overloads, and normalizing a renderer whitespace issue.

#### Changes

- Updated the public mod version to `0.3.9fix2`.

### 更新日志（中文）

#### 修复

- 进一步对齐星露谷原版社交界面逻辑，包括 Krobus 显示、未认识时的 `???`、送礼资格和打招呼任务过滤。
- 添加从原版裁出的 Krobus mugshot，并将同一份头像接入 Xaero Minimap 的 NPC 图标适配。
- 修正 Marnie 动物商店柜台路线点，并让 NPC 在路线终点自然走到方块中心，不再依赖最终吸附。
- 限制淘金闪光点和钓鱼气泡的生成区域，温泉、农场和下水道区域不再生成，并会清理已存在的非法水面点。
- 清理剩余工作区诊断：补齐 Bush 方块实体非空标注、删除未使用的生成 helper 重载，并规范一个渲染器文件的空白问题。

#### 变更

- 项目公开版本号更新为 `0.3.9fix2`。

## 0.3.9fix1 - 2026-05-17

### Update Log (English)

#### Fixes

- Raised the overworld wizard tower structure template by one block so newly generated towers no longer sink one block into the ground.
- Stopped Joja Mart NPC maintenance from running while no players are in the Stardew Valley dimension, preventing repeated Morris and cashier fresh-spawn loops while players are in the Overworld.
- Stopped Joja's maintenance tick from redundantly forcing camel merchant and traveling cart checks; those static merchants now also skip their own timed checks when Stardew Valley has no players.
- Disabled NPC movement debug snapshot/log work by default behind the `stardewcraft.npcMovementDebug` system property, removing hot-path debug overhead during normal play.

#### Changes

- Bumped `StardewValleyPrebuiltRegionInstaller.CURRENT_PREGEN_VERSION` to `5` so existing saves reinstall the updated pregen layout.
- Updated the public mod version to `0.3.9fix1`.
- Reduced NPC runtime bookkeeping by caching implemented movement entries and refreshing runtime/pathing metadata only when NPC capability data changes.
- Improved NPC path evaluation so NPCs avoid tall or cross-cell decor collisions such as Joja Mart shelves instead of treating those blocks as walkable space.

### 更新日志（中文）

#### 修复

- 将主世界法师塔结构模板整体抬高一格，新生成的法师塔不再陷进地里一格。
- Joja 超市 NPC 巡检现在只会在星露谷维度有玩家时运行，避免玩家在主世界时 Morris 和收银员反复 fresh-spawn 并拖慢服务器。
- 移除 Joja tick 对骆驼商人和旅行货车的重复强制巡检；这两个静态商人自己的定时巡检也会在星露谷无人时跳过。
- NPC 移动调试快照和日志默认关闭，仅在设置 `stardewcraft.npcMovementDebug` 时启用，减少正常游玩时的热路径开销。

#### 变更

- 将 `StardewValleyPrebuiltRegionInstaller.CURRENT_PREGEN_VERSION` 提升到 `5`，让旧存档重新安装更新后的 pregen 地图布局。
- 项目公开版本号更新为 `0.3.9fix1`。
- 缓存 NPC movement entry，并让 runtime/pathing 元数据只在 NPC capability 数据变化时刷新，减少每 tick 重复 bookkeeping。
- 改进 NPC 寻路节点判定，让 NPC 避开超市货架这类高碰撞或跨格装饰方块，不再把它们当成可走空间。

## 0.3.9 - 2026-05-17

### Update Log (English)

#### Headline Features

- Added the Stardew Valley 1.6-style Powers wallet page to the V-menu, following the active `PowersTab` / `Powers.json` layout model instead of the older unused skills-page wallet path.
- Added standalone wallet/power icon assets for Forest Magic, Dwarvish Translation Guide, Rusty Key, Club Card, Special Charm, Skull Key, Magnifying Glass, Dark Talisman, Magic Ink, Bear Paw, Spring Onion Mastery, and Key to the Town.
- Added client sync for `SpecialItems`, so wallet-style permanent unlocks can be displayed from authoritative player data instead of being inferred only from mail flags.
- Promoted the Skull Key and Dwarvish Translation Guide toward true Stardew-style special items: permanent, not sellable, not consumed, synced to player special-item data, and visible in the powers page.
- Added full item-tooltip rendering for item-backed powers in the V-menu, so special items show their real Minecraft/StardewCraft tooltip instead of a simplified hand-written hover label.

#### Wallet, Powers, and Special Items

- Added a new powers tab to the V-menu with the same nine-column icon rhythm used by Stardew Valley's power display.
- Added locked-power rendering using dark translucent silhouettes and `???` hover text.
- Added unlock checks that can use either a Stardew mail flag or a synced special-item id, preserving old-save compatibility while supporting the new special-item path.
- Added Skull Key special-item persistence when the key enters a player's inventory, including `HasSkullKey`, `stardewcraft:skull_key`, save, sync, and obtained feedback.
- Added Dwarvish Translation Guide special-item persistence using `HasDwarvishTranslationGuide` plus `stardewcraft:dwarvish_translation_guide`.
- Changed Dwarvish Translation Guide use behavior from instant consume to a short right-click reading action.
- Added local reading feedback for the Dwarvish Translation Guide: an immediate page-turn sound, additional page-turn sounds during use, and a visible sustained-use animation.
- Kept Dwarvish Translation Guide completion feedback private to the user instead of broadcasting the read/learn sound to nearby players.
- Added brown-themed tooltip border styling and special-item tooltip lines for the Dwarvish Translation Guide.
- Added special-item type presentation for the Dwarvish Translation Guide, matching the Skull Key / Rusty Key style of permanent reward items.
- Updated Dwarf language access so either the old mail flag or the new special-item unlock lets the player understand Dwarves.

#### UI and Menu Work

- Continued the large UI scale normalization pass, reducing direct large-atlas UV dependence in favor of standalone GUI textures and shared draw helpers.
- Expanded common GUI texture helpers for powers icons and tintable power rendering.
- Improved V-menu tooltip routing so inventory-backed UI entries can display native item tooltips with all custom injected Stardew lines intact.
- Improved inventory, crafting, leaderboard, shop, farm, building, chest, catalogue, quest, overnight, and other Stardew-style screens touched by the scaling pass.
- Improved GUI consistency for item rendering, menu boxes, tab interactions, hover text, button texture slices, and Stardew-style pixel scaling across GUI scales.
- Added or refined font and UI resources needed by the newer menu and tooltip presentation.

#### Leaderboards and Player Data

- Extended the leaderboard foundation added in the previous line with more player-data integration, client cache handling, metrics, categories, and snapshot sync refinement.
- Added player-data fields and sync coverage needed by powers, special items, crafting interactions, ranking snapshots, and other client-side displays.
- Improved player login synchronization for several gameplay systems that need reliable first-open client state.
- Added more server-authored data paths so menus do not depend on stale client guesses after login, dimension changes, or world reloads.

#### World, Locations, and Movement

- Continued the pre-generated map coordinate migration work, including a written ledger for tracked coordinate, version, and installation changes.
- Continued cleanup around Stardew Valley prebuilt-region installation, interior allocation, desert layout handling, quarry access, farm-entry barriers, and cross-dimension teleport placement.
- Consolidated interior and public-area protection logic so subspace protection is less scattered and easier to reason about.
- Improved portal hints, interior transitions, NPC routing support, and location-graph behavior touched by the coordinate migration pass.
- Improved biome patching, forage placement, artifact spots, coal forest clumps, quarry spawning, and map bootstrap behavior around newer world-layout assumptions.

#### NPCs, Shops, Quests, and Events

- Improved NPC movement and route-planning internals, including central movement service behavior, spawn management, path navigation, schedule runtime, and location graph usage.
- Improved NPC friendship overview sync and friendship-related command/debug paths.
- Refined shop services and purchase handling across several vendors, including item availability and interaction flows touched by the wallet/special-item work.
- Refined Dwarf interaction behavior so the language gate follows both legacy and new unlock data.
- Updated museum reward handling around special item rewards, including the Dwarvish Translation Guide path.
- Improved event/cutscene payloads, debug commands, camera/player runtime details, and wake-up scheduling touched by this release pass.

#### Items, Tools, Fishing, Warp, and Economy

- Improved Stardew item tooltip injection for special items and related permanent rewards.
- Improved fishing rod item data handling and treasure screen behavior touched by recent item-data work.
- Improved warp wand behavior, unlock payloads, teleport payloads, destination handling, and related UI feedback.
- Improved cooking, crafting inventory actions, shipping-bin menu behavior, and shop purchase payload handling.
- Added compatibility and category-registration refinements for some vanilla/Stardew item interactions.

#### Audio, Rendering, and Assets

- Improved Stardew music manager behavior and sound registration touched by the current feature pass.
- Updated several block entity renderers to align with current render helper and resource assumptions.
- Improved Junimo text/model resources and related community-center UI presentation.
- Added standalone powers icon resources and recorded source extraction coordinates for future auditing.
- Updated many model/resource JSON files touched by the latest asset normalization pass.

#### Localization and Documentation

- Added English and Chinese text for the new powers page, wallet entries, special-item tooltips, Dwarvish Translation Guide feedback, and related UI labels.
- Added or updated documentation for leaderboard planning and pre-generated coordinate migration tracking.
- Updated the public project version to `0.3.9`.

### 更新日志（中文）

#### 重点内容

- 新增 V 键菜单里的星露谷 1.6 风格“能力 / 钱包”页面，按当前原版 `PowersTab` / `Powers.json` 的显示方式复刻，而不是继续沿用旧版未实际绘制的钱包入口判断。
- 新增独立钱包/能力图标素材，覆盖森林魔法、矮人语手册、生锈钥匙、会员卡、特殊魅力、骷髅钥匙、放大镜、黑暗护符、魔法墨水、熊掌、青葱技术和城镇钥匙。
- 新增客户端 `SpecialItems` 同步，让永久特殊物品解锁可以从服务端玩家数据直接显示，不再只能依赖 mail flag 猜测。
- 将骷髅钥匙和矮人语手册推进到真正的星露谷特殊物品规格：永久保留、不可出售、不会被使用消耗、写入玩家特殊物品数据，并在能力页显示。
- 能力页里的物品型能力现在直接显示对应物品自己的完整 tooltip，不再只显示手写标题和描述。

#### 钱包、能力页与特殊物品

- 新增 V 键菜单能力页，使用接近原版星露谷的九列图标排布与间距。
- 新增未解锁能力的黑色半透明剪影显示和 `???` 悬浮提示。
- 新增能力解锁判定：同一条能力可以同时兼容旧 mail flag 与新 special item id，兼顾老存档和新数据结构。
- 骷髅钥匙进入玩家背包时会写入 `HasSkullKey` 和 `stardewcraft:skull_key`，并保存、同步和提示获得状态。
- 矮人语手册现在写入 `HasDwarvishTranslationGuide` 和 `stardewcraft:dwarvish_translation_guide`，成为永久特殊物品。
- 矮人语手册从“右键瞬间学习并消耗”改为“右键阅读一小段时间后学习”，使用后不消失。
- 矮人语手册新增本地阅读反馈：开始阅读立刻翻页，中途继续翻页，并使用更明显的持续使用动作。
- 矮人语手册完成阅读或重复阅读的声音只发给使用者本人，不会广播给附近玩家。
- 矮人语手册新增棕色主题 tooltip 边框、特殊物品类型显示和状态说明。
- 矮人语言理解判定现在同时认可旧 mail flag 与新特殊物品解锁，避免老存档失效。

#### UI 与菜单

- 继续推进大规模 UI 缩放规范化，将更多界面从直接采样大图集迁移到独立贴图和共享绘制 helper。
- 扩展通用 GUI 贴图 helper，支持能力图标和可染色能力图标绘制。
- 改进 V 键菜单 tooltip 分发，让背包物品型 UI 项可以显示原生物品 tooltip，并保留所有 StardewCraft 注入的自定义行。
- 继续修正背包、合成、排行榜、商店、农场、建筑、箱子、目录、任务、过夜结算等界面在 UI 缩放迁移中的细节。
- 改进物品绘制、菜单框、tab 交互、悬浮提示、按钮切片和星露谷像素缩放的一致性。
- 补充或调整新菜单与 tooltip 表现所需的字体和 UI 资源。

#### 排行榜与玩家数据

- 继续完善上一版加入的排行榜系统，补强客户端缓存、服务端快照、榜单指标、分类和同步路径。
- 扩展玩家数据字段与同步范围，支撑能力页、特殊物品、合成交互、排行榜快照和其他客户端展示。
- 改进玩家登录时的多系统同步，减少首次打开菜单时客户端状态过旧的问题。
- 将更多菜单展示改为服务端权威数据驱动，减少登录、切维度或重载世界后的客户端猜测。

#### 世界、地点与移动

- 继续推进预生成地图坐标迁移，并补充坐标、版本、安装状态的追踪文档。
- 继续清理星露谷预生成区域安装、室内分配、沙漠布局、采石场访问、农场入口屏障和跨维度传送落点。
- 合并并简化室内/公共区域保护逻辑，让 subspace 保护不再分散在多套事件里。
- 改进传送门提示、室内切换、NPC 路由支持和地点图行为，配合坐标迁移后的地图结构。
- 调整生物群系 patch、采集物、蚯蚓点、煤炭森林树桩、采石场生成和地图 bootstrap 等与新版地图布局相关的行为。

#### NPC、商店、任务与事件

- 改进 NPC 移动和路线规划底层，包括集中移动服务、生成管理、寻路、日程运行和地点图使用。
- 改进 NPC 好感度概览同步，以及好感度相关命令和调试路径。
- 调整多个商店服务和购买流程，覆盖商品可用性、交互流程和本轮特殊物品相关改动。
- 矮人交互逻辑现在会按旧 mail flag 或新特殊物品判断语言是否已解锁。
- 调整博物馆奖励路径，配合矮人语手册这类特殊物品奖励。
- 改进事件/剧情网络包、调试命令、镜头/玩家运行细节和早晨唤醒调度等本轮涉及路径。

#### 物品、工具、钓鱼、传送与经济

- 改进 Stardew 物品 tooltip 注入，特别是特殊物品与永久奖励物品的展示。
- 改进钓竿物品数据处理和宝箱界面相关行为。
- 改进传送法杖行为、解锁网络包、传送网络包、目的地处理和相关 UI 反馈。
- 改进烹饪、合成背包操作、出货箱菜单和商店购买网络包处理。
- 补充部分原版 / Stardew 物品交互兼容和分类注册细节。

#### 音频、渲染与资源

- 改进 Stardew 音乐管理器和本轮功能涉及的声音注册。
- 调整多个方块实体渲染器，使其更贴合当前渲染 helper 与资源路径假设。
- 改进祝尼魔文本、模型资源和社区中心相关 UI 表现。
- 新增独立能力页图标资源，并记录素材来源坐标，方便之后核对。
- 更新大量本轮资源规范化涉及的模型和资源 JSON。

#### 本地化与文档

- 补充英文和中文的能力页、钱包条目、特殊物品 tooltip、矮人语手册反馈和相关 UI 文本。
- 新增或更新排行榜规划、预生成坐标迁移等文档。
- 项目公开版本号更新为 `0.3.9`。

## 0.3.8-fix4 - 2026-05-14

### Update Log (English)

#### Fixes

- Fixed Stardew-style UI texture sampling and UV drift across non-4x Minecraft GUI scales by moving many atlas-dependent widgets to standalone PNG slices.
- Fixed V-menu layout regressions from the UI scaling pass, preserving the 4x9 Minecraft inventory grid and the original top tab placement.
- Fixed the V-menu top-left frame artifact by correcting the sliced menu tile resource instead of hiding it with layout offsets.
- Fixed the leaderboard page header and row styling, removing the metric icon from the title and making top-three rows visibly distinct.
- Fixed the leaderboard side tabs to follow the workbench-style icon tab behavior, hover tooltips, and SHWIP click sound.
- Fixed shop UI panel shadow layering so the upper shop panel no longer casts a dark overlay across the inventory area.
- Fixed shop money box and money digit alignment under non-4x GUI scale.

#### Changes

- Added the V-menu leaderboard system with server-authored snapshots, pagination, client cache, request/sync payloads, and money, mining, fishing, shipping, combat, and life metrics.
- Added reusable Stardew UI texture helpers for standalone PNG rendering, scaled item drawing, common buttons, arrows, boxes, dialogue parts, social icons, skill icons, and game menu widgets.
- Migrated many Stardew-style screens and HUD elements away from direct large-atlas UV rendering, including shop, quest log, billboard, overnight, geode, elevator, catalogue, workbench, TV, and common dialogue UI pieces.
- Added the UI atlas slicing manifest/tooling and a written UI scaling normalization standard for future UI work.
- Added leaderboard persistence hooks for player names, mine block statistics, bombed mine blocks, shipped item totals, and total shipping value.

#### Localization

- Added English and Chinese leaderboard text, metric descriptions, value formats, V-menu tab label updates, and related configuration labels.

### 更新日志（中文）

#### 修复

- 修复大量星露谷风格 UI 在 Minecraft 非 4x GUI scale 下的贴图采样、UV 漂移和缩放异常，逐步改为独立 PNG 切片绘制。
- 修复 UI 缩放迁移过程中 V 键菜单布局被误改的问题，保留 Minecraft 4x9 背包网格和原本的顶部 tab 位置。
- 修复 V 键菜单左上角脏块，改为修正切片资源本身，而不是用界面偏移遮挡。
- 修复排行榜页标题和榜单行样式，移除标题里的指标图标，并让前三名高亮更清晰。
- 修复排行榜侧边 tab，使其按工作台图标 tab 的交互、悬浮提示和 SHWIP 点击音效表现。
- 修复商店上半部分面板阴影层级错误，避免黑色阴影盖到下方背包区域。
- 修复商店金币框和金币数字在非 4x GUI scale 下的位置失调。

#### 改动

- 新增 V 键菜单排行榜系统，包含服务端排行榜快照、分页、客户端缓存、请求/同步网络包，以及财富、采矿、钓鱼、出货、战斗和生活类榜单。
- 新增可复用的星露谷 UI 独立贴图 helper，覆盖缩放物品绘制、通用按钮、箭头、面板、对话框部件、社交图标、技能图标和游戏菜单控件。
- 将大量星露谷风格界面和 HUD 从直接采样大合图迁移到独立 PNG 绘制，包括商店、任务日志、公告板、过夜结算、晶球、电梯、家具目录、工作台、电视和通用对话 UI 部件。
- 新增 UI atlas 切片清单/脚本，以及后续 UI 缩放规范化的书面标准。
- 新增排行榜所需的玩家名称、矿井方块、爆破方块、出货数量和出货总价值统计接入。

#### 本地化

- 补充英文和中文排行榜文本、榜单说明、数值格式、V 键菜单 tab 名称和相关配置文本。

## 0.3.8-fix3 - 2026-05-13

### Update Log (English)

#### Fixes

- Fixed a Lewis cutscene crash that could happen when the client disconnected while an event was ending.
- Fixed cutscene movement freezing so vertical motion is preserved and players are less likely to trigger flight checks.
- Fixed targeted bait losing its target fish data when inserted into and removed from fishing rods.
- Fixed Stardew Valley weather forcing vanilla overworld rain, so vanilla weather commands work normally again outside the Stardew Valley dimension.
- Fixed auto-grabbers not collecting held animal products such as cow milk, goat milk, sheep milk, and wool.
- Fixed auto-feed troughs failing to detect their barn or coop when placed as valid adjacent interior fixtures.
- Fixed auto-feed trough hay consumption so it now pulls from the owning farm's shared silo storage instead of the interacting player's personal key.
- Fixed silo, pasture grass, and wheat hay storage ownership so hay is credited to the farm where the action happens.
- Fixed Stardew bed interactions so players enter the sleeping pose before confirming sleep, can cancel back out of bed, and no longer get placed at incorrect offsets on custom bed models.
- Fixed Stardew multiplayer sleep voting so only players who remain in bed count toward the vote, while waiting sleepers continue recovering stamina each second.
- Fixed charged hoe range previews disappearing when aiming at protected Stardew yellow dirt.
- Fixed multiplayer silo managers staying visually unbuilt after construction when the silo belonged to a shared farm owner instead of the interacting member.
- Fixed hay hoppers and silo readouts resolving hay storage through the wrong player in shared farms, which could show 0/0 despite an existing silo.
- Fixed crab pots being blocked by public-area protection in Stardew Valley waterways.
- Fixed crab pot catches using one combined pool instead of separating ocean and freshwater catch pools.
- Fixed crab pot ownership so only the player who placed a crab pot can bait, collect, or remove it.
- Disabled external item automation for crab pots so pipes cannot bypass crab pot ownership.
- Fixed farm join accept/reject commands being hidden behind operator-only command registration in multiplayer.
- Increased glow radius for Small Glow Ring, Glow Ring, Iridium Band, and Glowstone Ring by about 50%.
- Fixed NPC-bound friendship doors rendering opaque instead of using the oak door cutout layer.
- Fixed seasonal leaf tinting registration for vanilla and Stardew leaves without applying the effect to cherry leaves.
- Fixed beverage items using the eating animation instead of Minecraft's drinking animation, including artisan drinks, milk, Joja Cola, clinic tonics, Ginger Ale, and Triple Shot Espresso.

#### Changes

- Auto-feed troughs now continuously perform low-frequency refill checks while the chunk is loaded, pulling silo hay into empty connected trough networks as needed.
- Shared-farm hay storage now aggregates legacy member-owned hay while using the farm owner as the canonical storage key for new hay.
- Stardew Valley weather sync now uses the custom Stardew weather state instead of mutating vanilla level weather.
- Custom Stardew beds now resolve their sleep anchor to the correct head block and use vanilla sleeping orientation/rendering behavior instead of applying custom entity position offsets.
- Added built-in Xaero's Minimap icon resources for StardewCraft NPCs, animals, Junimos, crows, and traveling merchants.
- Added NPC-bound friendship doors that use oak door visuals, let Stardew NPCs pass through, and block players until they meet the configured friendship requirement.

#### Localization

- Added or corrected small English and Chinese localization entries touched by the fix pass.

### 更新日志（中文）

#### 修复

- 修复刘易斯剧情在客户端断开连接、剧情结束回包时可能崩溃的问题。
- 修复剧情冻结玩家移动时清空竖直速度导致更容易触发飞行检测的问题。
- 修复针对性鱼饵装入钓竿再取出后丢失目标鱼数据、变回普通鱼饵的问题。
- 修复星露谷天气强行锁定主世界原版下雨，导致 `/weather` 指令无法正常关雨的问题。
- 修复自动采集器无法采集牛奶、羊奶、绵羊奶和羊毛等动物持有产物的问题。
- 修复自动喂食槽在合法贴着室内空气格摆放时识别不到所属鸡舍或畜棚，导致完全不会自动补草的问题。
- 修复自动喂食槽扣草时没有从所在农场的共享筒仓干草池扣除的问题。
- 修复筒仓、牧草和小麦产出干草时归属不稳定的问题，现在会优先按所在农场记入干草。
- 修复星露谷床交互流程，现在玩家会先进入躺床状态再确认是否睡觉，取消时会正常起床，并修复自定义床模型上的错误躺床偏移。
- 修复多人睡觉投票流程，现在只有仍然躺在床上的玩家会计入投票，等待投票期间仍会每秒恢复体力。
- 修复锄头蓄力范围预览在对准受保护的星露谷黄土时不显示的问题。
- 修复多人服务器中共享农场成员建造筒仓后，服务端提示已建成但管理界面仍显示未成型的问题。
- 修复共享农场里筒仓界面和喂料斗按错误玩家读取干草存储，导致已有筒仓仍显示 0/0 的问题。
- 修复星露谷公共水域因公共区域保护而无法放置蟹笼的问题。
- 修复蟹笼捕获物没有区分海水/淡水池子、所有产物混在一起随机的问题。
- 修复蟹笼所有权，现在只有放置者可以塞鱼饵、收取产物或拆除蟹笼。
- 禁用蟹笼的外部物品自动化接口，避免管道绕过蟹笼主人限制。
- 修复多人模式中 `/stardew farm accept` 和 `/stardew farm reject` 被管理员权限命令树误拦截的问题。
- 将小型光辉戒指、光辉戒指、铱环和光辉石戒指的发光半径提高约 50%。
- 修复绑定 NPC 的好感门没有使用橡木门 cutout 渲染层，导致透明区域显示为不透明的问题。
- 修正原版树叶和星露谷树叶的季节染色注册，并避免樱花树叶被季节染色影响。
- 修复饮品物品使用时播放吃东西动画的问题，现在酒、果汁、咖啡、牛奶、Joja 可乐、诊所药水、姜汁汽水和三倍浓缩咖啡会使用 Minecraft 的饮用动画。

#### 改动

- 自动喂食槽现在会在区块加载期间持续进行低频补草检查，按需从筒仓向空的连接喂食槽网络补充干草。
- 共享农场干草存储现在以农场主人作为新干草的统一归属，同时兼容读取和扣除旧版本成员名下的干草。
- 星露谷天气同步现在只使用自定义星露谷天气状态，不再改写原版维度天气。
- 自定义星露谷床现在会把睡眠锚点解析到正确的床头格，并使用原版睡眠朝向与渲染逻辑，不再手动给实体叠加位置偏移。
- 内置 Xaero 小地图图标资源，覆盖星野牧歌 NPC、动物、祝尼魔、乌鸦和旅行商人等实体。
- 新增可绑定 NPC 的好感门，外观复用橡木门，星露谷 NPC 可直接穿过，玩家需要达到配置的好感度后才能开门通行。

#### 本地化

- 补充或修正了本轮修复涉及的少量英文与中文文本。

## 0.3.8fix - 2026-05-08

基线版本：release: 0.3.8-alpha

### 本次我们做了什么

- 修复 NPC 对话期间会提前恢复行走的问题；对话现在会完整锁定 NPC 移动，关闭对话或玩家下线后会正确解锁。
- 优化 NPC 长距离移动的中间寻路点计算，减少室内外切换、高低差路径里的异常卡住与误判瞬移。
- 扩展星露谷物品到原版物品的一次性转换配方，补齐苹果、骨片、钻石、鸡蛋、绿宝石、羽毛、蜂蜜、墨汁、牛奶、鹦鹉螺壳、兔子脚、史莱姆球、羊毛等兼容入口。
- 新增基于 c 标签和本地兼容标签的原版配方适配，让更多原版合成与部分跨模组配方直接接受星露谷等价物品。
- 补上兔子脚相关酿造兼容，使星露谷兔子脚也能进入原版酿造链。
- 改进共享农场联机加入流程，客户端会同步“待审批加入”状态；已有加入申请时再创建农场会先确认，加入成功后的落地与起步资源发放也更顺。
- 放宽共享农场成员的日常系统权限，让作物、牧草、乌鸦、农场洞穴和每日结算更按成员所属农场生效，而不是只认房主。
- 增强离线玩家跨天补偿与晨间事件调度，避免多人环境里邮件、早晨事件和社区中心过场被静默跳过。
- 调整矿井与骷髅矿生态，重生成时会清理残留怪物，并重新收紧高层矿石与特殊房间节奏，减少一层就出现过量高价值矿的情况。
- 加入怪物召唤调试命令，并补充木乃伊坍塌的服务端同步、客户端渲染与爆炸处决链路，让木乃伊表现更接近原版星露谷。
- 修正鱼塘水体标签与鱼塘拉鱼交互，优化商店连续购买停止条件、电视烹饪频道解锁校验、Joja 路线细节、跨维度进出和时间对齐等边角问题。
- 将炸弹范围进一步削弱一档，避免当前版本的爆炸覆盖面偏大。

### 主要改动分类

#### NPC 与剧情

- 对话锁移动、关闭回包与登出清理补齐。
- NPC 路径中间点高度解析修正。
- 多人环境下的晨间事件、邮件与社区中心过场调度更稳定。

#### 物品兼容与配方

- 新增 Stardew 物品到原版物品的单向转换配方。
- 新增 c 标签桥接与 vanilla_compat 标签层。
- 覆写大量原版配方以接受钻石、蛋、奶、蜂蜜、羽毛、兔子脚、史莱姆球等星露谷等价物。
- 新增兔子脚酿造兼容。

#### 联机与共享农场

- 农场加入申请待处理状态同步到客户端。
- 加入申请与创建农场的冲突流程增加确认保护。
- 共享农场成员权限、传送、每日结算与农场洞穴逻辑继续向“真正共享”收敛。

#### 矿井、怪物与战斗

- 矿层重生成会清理残留怪物。
- 骷髅矿高层矿石与房间分布再平衡。
- 木乃伊倒地渲染、同步和处决逻辑补齐。
- 新增怪物召唤调试命令。

#### 其他修复

- 鱼塘可作为水体使用，并支持等待上钩时直接从鱼塘拉鱼。
- 商店长按购买会在背包鼠标堆叠装不下或余额不足时自动停止。
- 电视菜谱解锁改为校验当天实际播出的配方。
- 星露谷维度时间对齐、跨维度落点、传送效果与若干本地化文本继续修正。
