# 習慣打卡曆

以 Kotlin、Jetpack Compose 和 Room 實作的 Android 習慣追蹤器。打卡與提醒保存在本機，不需要帳號或網路連線。

## 建置與驗證

使用專案內的 Gradle Wrapper。開發環境需有 JDK（本專案以 JDK 21 驗證）、Android SDK Platform 36.1 和 Build Tools 36。可在 Android Studio 開啟根目錄，或設定好 `ANDROID_HOME` 後執行：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat -PwithPreview :app:assemblePreview
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:testDebugUnitTest '-Proborazzi.test.record=true'
.\gradlew.bat :app:assembleRelease
```

- Debug APK：`app/build/outputs/apk/debug/app-debug.apk`。預設使用 Android SDK 的偵錯簽章；若專案根目錄已有指定的偵錯簽章，則沿用它。
- 若手機已有正式版，請優先使用 `app/build/outputs/apk/preview/app-preview.apk` 試用。預覽版使用相同的程式與資源縮減設定、偵錯簽章及獨立的 `.preview` 套件名稱，不會讀取或覆蓋原有的打卡資料。
- Release 啟用 R8 和資源縮減。未提供發行簽章設定時只產生 `app/build/outputs/apk/release/app-release-unsigned.apk`，不能直接安裝。
- 畫面測試使用 Robolectric 和 Roborazzi，錄製結果放在 `app/build/outputs/roborazzi/`，不覆寫原始碼。要在專用測試手機或模擬器上跑安裝測試，另執行 `.\gradlew.bat :app:connectedDebugAndroidTest`。
- 支援 Android 7.0（API 24）以上。安裝更新前請確認簽章相同，不要為了更換簽章而解除安裝有重要紀錄的版本。

Windows 上若 `clean` 回報 `lint-cache` 的 JAR 正在使用，等其他建置結束後可先執行 `.\gradlew.bat --stop`，再以 `.\gradlew.bat --no-daemon :app:clean :app:assembleDebug` 重建。

## 行為與資料

- 以底部按鈕或左右滑動切換五個工作頁面。從左上角選單開啟「我的習慣」，點齒輪即可拖曳排序。順序會保存在本機，也用於每日打卡。
- 「每日打卡」依序顯示今天尚未記錄的習慣。便條左滑為完成、右滑為未完成，也可按下方按鈕；「復原上一筆」可撤回今天最近一筆記錄。切換頁面時請在便條外滑動。
- 月曆從週日起算。未完成天數只計入當月明確標記的日期，不含空白日期。點選日期可補登或將未完成改為完成。移除過去的完成紀錄前會要求確認，不能新增未來日期的打卡。
- 數據統計的完成度以選取月份的總天數為分母。連續天數跨月計算，今天尚未打卡時仍保留截至昨天的連續紀錄，明確標記未完成則中斷。
- 「項目設定 → 輸出資料」將單一習慣的名稱、建立時間、提醒設定和打卡紀錄存為 UTF-8 純文字 `.txt`。從「新增習慣 → 匯入資料」選取該檔，會在列表尾端另建習慣，不覆寫同名項目。檔案未加密，請妥善保管。
- 每個習慣可設多個每日提醒。開啟提醒或發送測試通知時才會請求通知權限。使用非精準鬧鐘，系統省電限制可能使通知延後。
- 開發者測試模式只會**新增**範例，不會取代現有習慣。清除全部資料需要另外確認。

## 維護

- `data/local`：Room 查詢及資料庫升級。`app/schemas/` 保存結構快照；變更資料表時請新增遷移和測試，不要以刪除資料庫代替升級。
- `ui`：`HabitViewModel` 管理選取狀態和寫入，`HabitApp` 負責導覽，各頁在 `ui/components/`。平時只查月曆可見日期與當日所有習慣的紀錄；完整的完成日期序列只由統計頁訂閱。
- `util`、`receiver`：日期與連續天數、通知及鬧鐘。時間採裝置當地時區，資料庫日期格式為 `yyyy-MM-dd`。
- `artwork/`：保留未使用的原始美術素材，不打包到 APK。
