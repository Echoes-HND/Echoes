# 字体资源说明 / Font assets

本目录的两个字体文件**不随仓库分发**（已在 `.gitignore` 中排除），原因是二者均为第三方字体，许可条件不允许再分发。

| 文件 | 字体 | 用途 | 说明 |
| --- | --- | --- | --- |
| `echoes_kai.ttf` | 芒种至盛夏始两万行楷 | 行楷（`FontStyle.RUNNING`，默认） | 覆盖 21000+ 汉字，文件约 18 MB |
| `echoes_yan.ttf` | 颜真卿多宝塔碑 | 「多宝塔」选项（`FontStyle.YAN`） | family 标注 *Non-Commercial Use*，仅限非商业使用 |

## 构建前需要做什么

把两个字体文件放进本目录，文件名必须与上表完全一致：

```
app/src/main/res/font/echoes_kai.ttf
app/src/main/res/font/echoes_yan.ttf
```

缺失时 `R.font.echoes_kai` / `R.font.echoes_yan` 无法解析，编译会直接失败——这是刻意保留的强约束，避免在字体缺失的情况下出包。

## 许可提示

`echoes_yan.ttf`（颜真卿多宝塔碑）字体元数据中标注为 *Non-Commercial Use*，仅可用于非商业场景。若要在商业产品中使用，请自行取得授权或替换为可商用字体，并同步修改 `ui/theme/Type.kt` 中的 `FontFamily` 指向。

字体版权归各自作者所有，本项目仅在本机编译时按需引用。
