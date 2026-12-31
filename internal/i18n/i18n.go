package i18n

import (
	"fmt"
	"os"
	"strings"
)

var Lang = detect()

func detect() string {
	for _, key := range []string{"CLAWROOT_LANG", "LANG", "LC_ALL", "LC_MESSAGES"} {
		v := strings.ToLower(os.Getenv(key))
		if v == "" {
			continue
		}
		switch {
		case strings.HasPrefix(v, "zh_tw"), strings.HasPrefix(v, "zh_hk"), strings.Contains(v, "hant"):
			return "zh-TW"
		case strings.HasPrefix(v, "zh"):
			return "zh-CN"
		case strings.HasPrefix(v, "ja"):
			return "ja"
		case strings.HasPrefix(v, "ko"):
			return "ko"
		case strings.HasPrefix(v, "ru"):
			return "ru"
		case strings.HasPrefix(v, "es"):
			return "es"
		case strings.HasPrefix(v, "de"):
			return "de"
		case strings.HasPrefix(v, "fr"):
			return "fr"
		case strings.HasPrefix(v, "pt"):
			return "pt"
		case strings.HasPrefix(v, "en"):
			return "en"
		}
	}
	return "en"
}

type entry struct {
	en   string
	zhCN string
	zhTW string
	ja   string
	ko   string
	ru   string
	es   string
	de   string
	fr   string
	pt   string
}

var messages = map[string]entry{
	"app.name": {
		en: "clawroot", zhCN: "clawroot", zhTW: "clawroot", ja: "clawroot",
		ko: "clawroot", ru: "clawroot", es: "clawroot", de: "clawroot",
		fr: "clawroot", pt: "clawroot",
	},
	"err.unknown_command": {
		en: "unknown command: %s", zhCN: "未知命令：%s", zhTW: "未知指令：%s", ja: "不明なコマンド: %s",
		ko: "알 수 없는 명령: %s", ru: "неизвестная команда: %s", es: "comando desconocido: %s",
		de: "unbekannter Befehl: %s", fr: "commande inconnue : %s", pt: "comando desconhecido: %s",
	},
	"err.container_missing": {
		en: "container not found: %s", zhCN: "容器不存在：%s", zhTW: "容器不存在：%s", ja: "コンテナが見つかりません: %s",
		ko: "컨테이너를 찾을 수 없습니다: %s", ru: "контейнер не найден: %s", es: "contenedor no encontrado: %s",
		de: "Container nicht gefunden: %s", fr: "conteneur introuvable : %s", pt: "contêiner não encontrado: %s",
	},
	"err.container_exists": {
		en: "container already exists: %s", zhCN: "容器已存在：%s", zhTW: "容器已存在：%s", ja: "コンテナは既に存在します: %s",
		ko: "컨테이너가 이미 있습니다: %s", ru: "контейнер уже существует: %s", es: "el contenedor ya existe: %s",
		de: "Container existiert bereits: %s", fr: "le conteneur existe déjà : %s", pt: "contêiner já existe: %s",
	},
	"err.bad_name": {
		en: "invalid container name: %s", zhCN: "容器名无效：%s", zhTW: "容器名稱無效：%s", ja: "無効なコンテナ名: %s",
		ko: "잘못된 컨테이너 이름: %s", ru: "недопустимое имя контейнера: %s", es: "nombre de contenedor inválido: %s",
		de: "ungültiger Containername: %s", fr: "nom de conteneur invalide : %s", pt: "nome de contêiner inválido: %s",
	},
	"err.network": {
		en: "network error: %v", zhCN: "网络错误：%v", zhTW: "網路錯誤：%v", ja: "ネットワークエラー: %v",
		ko: "네트워크 오류: %v", ru: "ошибка сети: %v", es: "error de red: %v",
		de: "Netzwerkfehler: %v", fr: "erreur réseau : %v", pt: "erro de rede: %v",
	},
	"install.resolving": {
		en: "resolving image %s", zhCN: "正在解析镜像 %s", zhTW: "正在解析映像 %s", ja: "イメージを解決中 %s",
		ko: "이미지 확인 중 %s", ru: "поиск образа %s", es: "resolviendo imagen %s",
		de: "Image wird ermittelt %s", fr: "résolution de l'image %s", pt: "resolvendo imagem %s",
	},
	"install.downloading": {
		en: "downloading from %s", zhCN: "正在从 %s 下载", zhTW: "正在從 %s 下載", ja: "%s からダウンロード中",
		ko: "%s 에서 다운로드 중", ru: "загрузка с %s", es: "descargando desde %s",
		de: "Download von %s", fr: "téléchargement depuis %s", pt: "baixando de %s",
	},
	"install.extracting": {
		en: "extracting rootfs", zhCN: "正在解压根文件系统", zhTW: "正在解壓根檔案系統", ja: "ルートファイルシステムを展開中",
		ko: "루트 파일시스템 압축 해제 중", ru: "распаковка rootfs", es: "extrayendo rootfs",
		de: "Rootfs wird entpackt", fr: "extraction du rootfs", pt: "extraindo rootfs",
	},
	"run.missing": {
		en: "container %s is missing %s; run: clawroot repair %s", zhCN: "容器 %s 缺少 %s，请运行：clawroot repair %s",
		zhTW: "容器 %s 缺少 %s，請執行：clawroot repair %s", ja: "コンテナ %s に %s がありません。clawroot repair %s を実行してください",
		ko: "컨테이너 %s 에 %s 이(가) 없습니다. clawroot repair %s 를 실행하세요", ru: "в контейнере %s отсутствует %s; выполните: clawroot repair %s",
		es: "al contenedor %s le falta %s; ejecuta: clawroot repair %s", de: "im Container %s fehlt %s; bitte ausführen: clawroot repair %s",
		fr: "le conteneur %s n'a pas %s ; lancez : clawroot repair %s", pt: "o contêiner %s não tem %s; execute: clawroot repair %s",
	},
	"run.loader": {
		en: "container %s is missing the dynamic loader %s; run: clawroot repair %s", zhCN: "容器 %s 缺少动态装载器 %s，请运行：clawroot repair %s",
		zhTW: "容器 %s 缺少動態載入器 %s，請執行：clawroot repair %s", ja: "コンテナ %s に動的ローダー %s がありません。clawroot repair %s を実行してください",
		ko: "컨테이너 %s 에 동적 로더 %s 이(가) 없습니다. clawroot repair %s 를 실행하세요", ru: "в контейнере %s отсутствует динамический загрузчик %s; выполните: clawroot repair %s",
		es: "al contenedor %s le falta el cargador dinámico %s; ejecuta: clawroot repair %s", de: "im Container %s fehlt der dynamische Lader %s; bitte ausführen: clawroot repair %s",
		fr: "le conteneur %s n'a pas le chargeur dynamique %s ; lancez : clawroot repair %s", pt: "o contêiner %s não tem o carregador dinâmico %s; execute: clawroot repair %s",
	},
	"install.wsl_importing": {
		en: "importing %s into WSL", zhCN: "正在把 %s 导入 WSL", zhTW: "正在把 %s 匯入 WSL", ja: "%s を WSL にインポート中",
		ko: "%s 을(를) WSL로 가져오는 중", ru: "импорт %s в WSL", es: "importando %s en WSL",
		de: "%s wird in WSL importiert", fr: "importation de %s dans WSL", pt: "importando %s para o WSL",
	},
	"install.patching": {
		en: "configuring container", zhCN: "正在配置容器", zhTW: "正在配置容器", ja: "コンテナを設定中",
		ko: "컨테이너 구성 중", ru: "настройка контейнера", es: "configurando contenedor",
		de: "Container wird konfiguriert", fr: "configuration du conteneur", pt: "configurando contêiner",
	},
	"install.done": {
		en: "installed %s", zhCN: "已安装 %s", zhTW: "已安裝 %s", ja: "%s をインストールしました",
		ko: "%s 설치 완료", ru: "установлено: %s", es: "%s instalado",
		de: "%s installiert", fr: "%s installé", pt: "%s instalado",
	},
	"install.failed": {
		en: "installation failed: %v", zhCN: "安装失败：%v", zhTW: "安裝失敗：%v", ja: "インストール失敗: %v",
		ko: "설치 실패: %v", ru: "ошибка установки: %v", es: "falló la instalación: %v",
		de: "Installation fehlgeschlagen: %v", fr: "échec de l'installation : %v", pt: "falha na instalação: %v",
	},
	"remove.done": {
		en: "removed %s", zhCN: "已删除 %s", zhTW: "已刪除 %s", ja: "%s を削除しました",
		ko: "%s 삭제 완료", ru: "удалено: %s", es: "%s eliminado",
		de: "%s entfernt", fr: "%s supprimé", pt: "%s removido",
	},
	"check.ok": {
		en: "integrity ok: %s", zhCN: "完整性检查通过：%s", zhTW: "完整性檢查通過：%s", ja: "整合性は正常: %s",
		ko: "무결성 정상: %s", ru: "целостность в порядке: %s", es: "integridad correcta: %s",
		de: "Integrität in Ordnung: %s", fr: "intégrité correcte : %s", pt: "integridade ok: %s",
	},
	"check.issues": {
		en: "%d issue(s) found", zhCN: "发现 %d 个问题", zhTW: "發現 %d 個問題", ja: "%d 件の問題を検出",
		ko: "%d개 문제 발견", ru: "найдено проблем: %d", es: "%d problema(s) encontrados",
		de: "%d Problem(e) gefunden", fr: "%d problème(s) détecté(s)", pt: "%d problema(s) encontrados",
	},
	"repair.started": {
		en: "repairing %s", zhCN: "正在修复 %s", zhTW: "正在修復 %s", ja: "%s を修復中",
		ko: "%s 복구 중", ru: "восстановление %s", es: "reparando %s",
		de: "%s wird repariert", fr: "réparation de %s", pt: "reparando %s",
	},
	"repair.done": {
		en: "repair finished, %d file(s) restored", zhCN: "修复完成，已恢复 %d 个文件", zhTW: "修復完成，已還原 %d 個檔案",
		ja: "修復完了、%d ファイルを復元", ko: "복구 완료, %d개 파일 복원", ru: "восстановление завершено, файлов: %d",
		es: "reparación completada, %d archivo(s) restaurados", de: "Reparatur beendet, %d Datei(en) wiederhergestellt",
		fr: "réparation terminée, %d fichier(s) restauré(s)", pt: "reparo concluído, %d arquivo(s) restaurados",
	},
	"complete.done": {
		en: "file completion finished, %d file(s) added", zhCN: "文件补全完成，已补齐 %d 个文件", zhTW: "檔案補全完成，已補齊 %d 個檔案",
		ja: "ファイル補完完了、%d ファイルを追加", ko: "파일 보완 완료, %d개 추가", ru: "дополнение файлов завершено, добавлено: %d",
		es: "archivos completados, %d añadidos", de: "Dateien ergänzt, %d hinzugefügt",
		fr: "fichiers complétés, %d ajouté(s)", pt: "arquivos completados, %d adicionados",
	},
	"config.saved": {
		en: "saved %s = %s", zhCN: "已保存 %s = %s", zhTW: "已儲存 %s = %s", ja: "%s = %s を保存しました",
		ko: "%s = %s 저장됨", ru: "сохранено %s = %s", es: "guardado %s = %s",
		de: "gespeichert %s = %s", fr: "%s = %s enregistré", pt: "%s = %s salvo",
	},
	"mirror.probing": {
		en: "probing mirror %s", zhCN: "正在探测镜像 %s", zhTW: "正在探測鏡像 %s", ja: "ミラー %s を確認中",
		ko: "미러 확인 중 %s", ru: "проверка зеркала %s", es: "probando espejo %s",
		de: "Spiegel wird geprüft %s", fr: "test du miroir %s", pt: "testando espelho %s",
	},
	"boot.welcome": {
		en: "welcome to clawroot", zhCN: "欢迎使用 clawroot", zhTW: "歡迎使用 clawroot",
		ja: "clawroot へようこそ", ko: "clawroot에 오신 것을 환영합니다", ru: "добро пожаловать в clawroot",
		es: "bienvenido a clawroot", de: "willkommen bei clawroot", fr: "bienvenue sur clawroot",
		pt: "bem-vindo ao clawroot",
	},
}

func T(key string, args ...any) string {
	return Tf(key, args...)
}

func Tf(key string, args ...any) string {
	e, ok := messages[key]
	if !ok {
		return key
	}
	return fmt.Sprintf(pick(e), args...)
}

func pick(e entry) string {
	switch Lang {
	case "zh-CN":
		return e.zhCN
	case "zh-TW":
		return e.zhTW
	case "ja":
		return e.ja
	case "ko":
		return e.ko
	case "ru":
		return e.ru
	case "es":
		return e.es
	case "de":
		return e.de
	case "fr":
		return e.fr
	case "pt":
		return e.pt
	default:
		return e.en
	}
}
