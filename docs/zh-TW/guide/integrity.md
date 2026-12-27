# 完整性與修復

每個容器都會儲存一份檔案清單。ClawRoot 用它發現缺失檔案、大小或許可權變化以及
失效的可執行檔案，並從快取的映象恢復。

```bash
clawroot check debian
clawroot check debian --deep --pkg
clawroot repair debian
clawroot complete debian --download
```

- `check` 將 rootfs 與清單比對，包括動態載入器。
- `repair` 從映象快取恢復缺失或變化的檔案。
- `complete` 補全所有缺失檔案；快取為空時加 `--download` 重新下載映象。

配置預設值：

```bash
clawroot config set integrity_check true
clawroot config set integrity_deep false
clawroot config set auto_repair false
```

Android 應用裡容器卡片的「更多」中提供了同樣的操作。安裝完成後的鉤子也會恢復
清單裡記錄的可執行許可權。
