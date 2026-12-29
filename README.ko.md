# <img src="docs/images/icon.svg" width="40" height="40" alt="" align="top"> Modern Terminal for Eclipse

**Eclipse 안에서 Claude Code를 실행.**\
Modern Terminal은 한글 등 넓은 문자, 전체 화면 프로그램, 최신 키 입력을 제대로 처리하는 Eclipse 터미널 뷰.\
Claude Code, Codex CLI, vim, less, htop이 Windows Terminal과 같이 편집기 옆에서 동작하고, Claude 답의 경로를 Ctrl+클릭하면 그 파일이 열림.\
Eclipse Terminal을 fork한 것으로, 별도 뷰 **Modern Terminal**로 기존 터미널 옆에 설치됨.

[English README](README.md)

![Java 편집기 옆 Modern Terminal의 Claude Code, OrderService.java 수정 전 확인](docs/images/claude-hero.png)

| 한글로 답하는 Claude Code, 표 열 정렬 정상 | Claude 답의 .md 경로를 Ctrl+클릭해 Markdown Viewer로 열기 |
|---|---|
| ![Modern Terminal을 한글로 요약한 Claude Code 답, 한글 정렬 정상](docs/images/claude-ko.png) | ![Claude Code가 말한 설계 문서를 옆의 Markdown Viewer로 연 화면](docs/images/claude-mdviewer.png) |

| 한 뷰를 2x2로 분할한 SSH 세션 4개, 한 서버에서 Claude Code | 저장된 SSH 세션 |
|---|---|
| ![SSH 탭 4개를 2x2로 분할: 로그, vmstat, git log, Claude Code](docs/images/ssh-split.png) | ![Files 뷰 위에 띄운 저장된 세션의 SSH 설정 창](docs/images/ssh-dialog.png) |

| 스크롤백 찾기 (Ctrl+Shift+F) | 셸 통합: 실패한 명령 표시 | 글자와 다른 링크는 먼저 확인 |
|---|---|---|
| ![빌드 로그에서 찾기, 두 번째 ERROR 선택](docs/images/find.png) | ![실패한 명령의 프롬프트 왼쪽에 빨간 표시](docs/images/shell-integration.png) | ![실제 주소를 보여 주는 Open Link 확인 창](docs/images/link-confirm.png) |

## 개선·추가 내용

| | Eclipse Terminal | Modern Terminal |
|---|---|---|
| 한글·중국어·일본어 | 1칸으로 계산: 줄이 깨지고 커서가 밀림 | 다른 터미널과 같이 2칸 (East Asian Width) |
| 이모지·결합 문자 | 쪼개지거나 겹침 | 하나의 글자 묶음(grapheme cluster)으로 표시 (ZWJ 이모지, 국기, 피부색, 악센트), Ghostty·Windows Terminal과 같은 방식; 설정으로 셸처럼 코드 포인트 단위로 셀 수 있음 (wcwidth: 프롬프트에서 이모지를 고쳐도 커서가 맞음, SSH 연결과 Windows 로컬 터미널에서, 콘솔도 같은 방식으로 셈), mode 2027을 켠 프로그램은 클러스터 단위 |
| 전체 화면 프로그램 (vim, less, htop, Claude Code) | 스크롤 기록 위에 그려 잔상이 남음 | 대체 화면 버퍼: 종료하면 셸 화면이 그대로 돌아옴, 화면 맨 위부터 잡은 영역을 스크롤하는 프로그램(대체 화면 없이 쓰는 Codex)도 지나간 줄이 스크롤 기록에 남음 (xterm과 같음) |
| 마우스 | 프로그램에 전달 안 됨 | 요청한 프로그램에 전달 (클릭, 휠, 드래그, SGR 방식) |
| DEC 모드, 브래킷 붙여넣기, 커서 숨김, 흐린 글자 | 일부만 | 지원 |
| Shift+Enter | 바로 실행 | Claude Code·Codex 등에서 줄바꿈 (웹과 같은 습관) |
| Shift+Tab | 백탭으로 전달 안 됨 (Windows에서는 포커스가 밖으로 이동) | 프로그램에 전달 (백탭): Claude Code·OpenCode 모드 전환 |
| 그 밖의 수식키 | Delete, Ctrl+Alt, Ctrl+숫자의 수식키가 빠짐 | xterm과 같이 전달: Codex에서 Ctrl+Delete·Alt+Delete로 단어 지우기, WSL의 Codex에서 Ctrl+Alt+V로 그림 붙여넣기, vim에서 Ctrl+6. Eclipse 단축키로 지정된 키는 Eclipse가 처리(Ctrl+3 = Quick Access), 전체 화면 프로그램 안의 Alt+Up만 예외로 프로그램에 전달(Codex의 대기 메시지 편집) |
| 줄바꿈이 든 붙여넣기 | 바로 실행 | 셸이 브래킷 붙여넣기를 켜지 않았으면 먼저 확인, 끝에 줄바꿈 하나만 있는 한 줄도 (설정으로 끄기), 붙여넣은 글자가 브래킷 붙여넣기를 일찍 끝낼 수 없음 |
| 명령 입력창 | 한 줄 | 여러 줄 (Shift+Enter), 기록 유지 |
| 탭 | 뷰마다 한 줄 | 탭을 가장자리로 끌어 화면 분할, 재시작 후 배치 복원, Ctrl+Tab으로 직전에 쓴 탭으로 이동 (분할 칸 포함, 편집기의 Ctrl+F6처럼 Ctrl을 누른 채 Tab을 더 누르면 더 이전 탭), 실패로 끝난 프로그램의 탭은 종료 코드와 함께 남음 (Windows Terminal과 같음) |
| Ctrl+클릭 | URL과 단순 파일 경로 | 괄호·따옴표·백틱 안 경로, Windows 절대 경로, WSL 경로(`/mnt/c/...`, `/home/...`), 한글 경로, 앞에 아이콘이나 글자가 붙은 URL(Claude Code 출력)도 열기 |
| 하이퍼링크 (OSC 8) | 무시 | Ctrl+클릭으로 열기: `ls --hyperlink`, gcc 등, http·https·로컬 파일 링크만, 2048자 이하, 버퍼에 동시에 다른 링크 1000개까지, 보이는 글자와 다른 곳을 가리키는 링크는 주소를 먼저 보여 줌 (Ctrl+클릭 절 참고) |
| 파일 끌어 놓기 | 지원 안 함 | 경로 입력, 셸에 맞게 따옴표 처리 (bash, cmd, PowerShell) |
| 색 | 글자색을 시스템에서 가져옴: 다크 테마에서 거의 검정 | Tango 기반, Eclipse 테마에 맞춤, Tango Dark·Light·Classic 프리셋 |
| 셸 통합 (OSC 133) | 없음 | Ctrl+Up/Down으로 프롬프트 사이 이동, 실패한 명령 표시, 마지막 명령 출력 복사 |
| 찾기 | 없음 | Ctrl+Shift+F: 스크롤 기록 포함, 대소문자 구분, 정규식, 위·아래 |
| OSC 52 | 무시 | 프로그램이 로컬 클립보드로 복사 (SSH 너머 vim, tmux 포함), 클립보드 읽기는 허용 안 함 |
| BEL, OSC 9, OSC 777 | 무시 | 탭에 표시, Eclipse가 뒤에 있으면 데스크톱 알림, 소리 없음 |
| 기본값 | 블록 커서, 1000줄 | 세로 막대 커서, 선택 시 복사, 10000줄 |
| SSH | JSch 0.1.55 | Apache MINA SSHD, OpenSSH 방식 known_hosts, 세션 저장 |
| SFTP | 없음 | Files 뷰: 탐색, 전송, 원격 파일을 Eclipse에서 편집, 셸 폴더 따라가기 |

- 로컬 셸 (cmd, PowerShell, Git Bash, WSL 배포판은 시작 시 자동 감지)과 SSH 지원
- Windows 로컬 셸은 Windows Terminal이 쓰는 콘솔(OpenConsole 1.25, 동봉)에서 실행, 콘솔도 터미널과 같은 방식으로 글자 폭을 셈
  - 이 콘솔을 불러오거나 시작하지 못하면 이전처럼 Windows 콘솔을 씀

## 요구 사항

- Eclipse 2026-09 (4.41)에서 확인, 2026-06 (4.40)도 동작 예상, Java 21 이상
- Eclipse Terminal이 들어 있는 Eclipse IDE 패키지 (PTY 라이브러리 `org.eclipse.cdt.core.native` 사용)
- Windows 10/11, Linux에서 확인 (macOS는 미확인)
- SSH와 Files 뷰: Apache MINA SSHD 2.19 이상 2.x (`org.apache.sshd.osgi`, `org.apache.sshd.sftp`)
  - EGit이 들어 있는 Eclipse IDE 패키지에는 모두 포함 (JGit이 SSH에 사용), 예: IDE for Java Developers, IDE for Enterprise Java, Eclipse 2026-09는 2.19.0
  - 그 밖의 패키지: 설치할 때 켜져 있는 업데이트 사이트(예: Eclipse 릴리스 사이트 `https://download.eclipse.org/releases/2026-09`)에서 받을 수 있어야 함

## 설치

- Eclipse Marketplace: 실행 중인 Eclipse에 버튼을 끌어 놓기, 또는 Help → Eclipse Marketplace에서 "Modern Terminal" 검색 ([목록](https://marketplace.eclipse.org/content/modern-terminal))

  [![Drag to your running Eclipse workspace to install Modern Terminal](https://marketplace.eclipse.org/modules/custom/eclipsefdn/eclipsefdn_marketplace/images/btn-install.svg)](https://marketplace.eclipse.org/marketplace-client-intro?mpc_install=7574373 "Drag to your running Eclipse workspace to install Modern Terminal")

- 업데이트 사이트: Help → Install New Software → Work with에 `https://insjang.github.io/eclipse-modern-terminal/updates/` 입력 → Modern Terminal 체크 → 설치 → 재시작
  - 코드 서명이 없어 신뢰 여부를 물음: Trust Selected
  - 이후 Help → Check for Updates로 업데이트
- Eclipse 2026-09 이하: 기본 업데이트 사이트에 최신 릴리스가 들어 있어, 어떤 플러그인이든 설치·업데이트할 때 Eclipse 자체의 부품 일부가 새 버전으로 섞이고 Eclipse가 다시 시작되지 않을 수 있음 ([eclipse-equinox/p2#1119](https://github.com/eclipse-equinox/p2/issues/1119)). 미리 아래 중 하나를 적용
  - Install New Software: "Contact all update sites during install to find required software" 체크 해제
  - Marketplace 또는 Check for Updates: Preferences → Install/Update → Available Software Sites에서 주소에 `latest`가 들어간 사이트 체크 해제
  - 또는 Eclipse 2026-12 사용
- 열기: Window → Show View → Other... → Modern Terminal, 또는 Ctrl+Alt+Shift+M
  - Ctrl+Alt+M: 선택한 리소스 위치에서 터미널 열기
  - 에디터에서 Ctrl+Alt+Enter (또는 컨텍스트 메뉴의 Run Selected Text in Modern Terminal): 선택한 글자를 Modern Terminal에 보이는 터미널에서 실행 (붙여넣은 뒤 Enter)
  - 붙여넣기는 Shift+Insert 또는 Ctrl+Shift+V. Ctrl+V는 xterm처럼 프로그램으로 감: bash에서는 다음 키를 글자 그대로 넣으므로, Ctrl+V 뒤에 붙여넣으면 붙여넣기 표식이 줄에 들어감 (`^[[200~...`)
  - 두 터미널을 함께 설치할 수 있도록 Eclipse Terminal의 단축키(Ctrl+Alt+Shift+T, Ctrl+Alt+T)와 다르게 지정
- 제거: Help → About Eclipse IDE → Installation Details → Installed Software → Modern Terminal → Uninstall

## 설정

- Preferences → Modern Terminal (하위에 Local Terminal)
- 색, 커서, 선택 시 복사, 버퍼 줄 수, 셸 목록은 Eclipse Terminal 설정과 별개
- Load Presets: Modern Terminal Defaults (Restore Defaults 값), Tango Dark, Tango Light, Classic Terminal (Eclipse Terminal 색), Eclipse Light, Eclipse Dark

## 찾기

- 터미널에서 Ctrl+Shift+F: 위쪽에 찾기 표시줄 (선택한 글자가 있으면 그 글자로)
- 입력하면 마지막 일치 항목, Enter는 위쪽 항목, Shift+Enter는 아래쪽 항목, 끝에 닿으면 반대편으로, 찾은 부분을 선택하고 화면에 보이게 스크롤
- Aa: 대소문자 구분, .*: Java 정규식
- 개수는 "n of m" 또는 "more than 10000 matches"로 표시, 개수 상한과 관계없이 위·아래 이동은 모든 일치 항목에 도달
- 검색은 0.5초가 지나면 멈춤 ("The regular expression takes too long"), 끝없이 되돌아가는 정규식도 Eclipse를 멈추게 하지 못함
- 다음 줄로 이어진 긴 줄은 한 줄로 검색, 한글·CJK·이모지 같은 넓은 문자도 칸 위치에 맞게 선택
- Esc로 닫으면 터미널로 포커스 복귀, 다시 Ctrl+Shift+F면 찾기 표시줄로 포커스 이동
- 새 출력이 오면 전과 같이 끝으로 스크롤: 프로그램이 출력 중일 때 찾은 위치를 보려면 뷰 툴바의 Scroll Lock 켜기

## Ctrl+클릭

- 터미널 내용은 프로그램과 서버가 보내는 것이므로 Ctrl+클릭(경로, URL, OSC 8 링크)으로는 아무것도 실행하지 않음
- 파일은 Eclipse 에디터로 열기 (Eclipse에 맞는 에디터가 없으면 텍스트 에디터), Eclipse 밖의 프로그램이나 OLE 에디터로는 열지 않음
- Windows에서만 PDF, 이미지(pdf, png, jpg, jpeg, gif, bmp), 매크로를 담을 수 없는 Office 문서(xlsx, docx, pptx)를 시스템 프로그램으로 열 수 있고, 그때도 전체 경로를 보여 주고 먼저 물어봄
  - 사용자가 Eclipse 밖의 프로그램과 연결해 둔 파일(환경설정 > General > Editors > File Associations에서 System Editor나 직접 지정한 프로그램)도 같은 질문 뒤 그 프로그램으로 열기, 매크로를 담을 수 있는 형식(xlsm, docm, xls, doc, ppt, odt 등)이면 질문에 그 경고를 함께 보여 줌
  - Windows가 열지 않고 실행하는 파일(exe, bat, cmd, ps1, vbs, js, hta, lnk, msi, scr, reg, jar, Office 추가 기능 등)은 연결과 상관없이 터미널 링크로는 절대 열지 않음
  - Office 문서는 내용도 이름과 같아야 함: 첫 바이트부터 ZIP 패키지여야 하고, 매크로 프로젝트, ActiveX, 리본 사용자 지정, 포함된 개체, 하이퍼링크가 아닌 외부 연결(원격 템플릿)이 없어야 함. 이름만 바꾼 옛 바이너리 문서, 매크로가 든 문서, 템플릿을 불러오는 문서는 거부
  - 심볼릭 링크·정션이면 가리키는 실제 파일로 판단하고 그 파일을 열기, 이름은 Windows가 읽는 방식으로 판단 (끝의 점·공백 무시), 대체 데이터 스트림(`a.exe:x.pdf`)과 네트워크(UNC) 경로는 거부
  - Linux·macOS에서는 항상 Eclipse 안에서 열기 (xdg-open은 이름이 아니라 내용으로 프로그램을 고름)
- 웹 링크는 브라우저로 열기, 보이는 글자가 주소와 다른 OSC 8 링크는 주소를 먼저 보여 줌 (호스트는 ASCII(punycode), 특수 문자는 이스케이프)
- OSC 8 파일 링크는 이 PC의 파일만 열고, 다른 호스트를 가리키면 무시
- 폴더는 워크스페이스 안이면 Project Explorer에서 보여 주고, 밖이면 시스템 파일 탐색기로 열기
- Claude Code처럼 프로그램이 마우스를 받는 중에도 Ctrl+클릭과 밑줄이 동작
- Ctrl을 누르면 클릭으로 열리는 것에만 밑줄: URL, OSC 8 링크, 실제로 있는 파일·폴더

경로, URL, OSC 8 링크 위에서 우클릭하면 할 수 있는 일이 메뉴 맨 위에 나옴 (프로그램이 마우스를 받는 중에는 Shift+우클릭):

- 파일: Open (Ctrl+클릭과 같음), Open in Web Browser (HTML), Copy Path, Show in Project Explorer (워크스페이스 안), Open in System Explorer (그 폴더)
- 폴더: Copy Path, Show in Project Explorer, Open in System Explorer
- URL: Open Link, Copy Link
- Copy Path는 이 PC의 경로를 복사: WSL 경로는 Windows 경로로 (`/mnt/d/a`는 `D:\a`)

## 셸 통합 (OSC 133)

- 프롬프트를 표시하는 셸 (OSC 133, VS Code·Windows Terminal과 같은 방식)에서 사용 가능
- Ctrl+Up, Ctrl+Down: 뷰 맨 위 프롬프트의 이전·다음 프롬프트로 이동, 화면에 프롬프트 표시가 있으면 이 키는 셸로 보내지 않음, 표시가 없거나 vim·tmux 등의 대체 화면에서는 전과 같이 프로그램으로 전달
- 실패한 명령 (종료 코드가 0이 아님)의 프롬프트 왼쪽에 빨간 막대
- 컨텍스트 메뉴의 Copy Output of Last Command: 마지막 명령의 출력을 선택하고 복사
- 표시는 줄과 함께 스크롤 기록으로 올라가고, 줄이 버퍼에서 빠지면 함께 사라짐
- 셸에 아무것도 주입하지 않음: 셸 시작 파일에 아래 중 하나 추가 (OSC 7 설정이 있으면 그 뒤에 두어야 먼저 실행되어 종료 코드를 받음)

bash (`~/.bashrc`):

```bash
# Modern Terminal: mark prompts, commands and their exit status (OSC 133)
__mt_osc133() {
	printf '\e]133;D;%s\a\e]133;A\a' "$?"
}
PROMPT_COMMAND="__mt_osc133${PROMPT_COMMAND:+;$PROMPT_COMMAND}"
PS1="$PS1"'\[\e]133;B\a\]'
PS0='\e]133;C\a'
```

zsh (`~/.zshrc`):

```zsh
# Modern Terminal: mark prompts, commands and their exit status (OSC 133)
__mt_osc133_precmd() {
	printf '\e]133;D;%s\a\e]133;A\a' "$?"
}
__mt_osc133_preexec() {
	printf '\e]133;C\a'
}
autoload -Uz add-zsh-hook
precmd_functions=(__mt_osc133_precmd $precmd_functions) # first, to see the exit status
add-zsh-hook preexec __mt_osc133_preexec
PS1="$PS1"$'%{\e]133;B\a%}'
```

- WezTerm·Windows Terminal의 셸 통합 스크립트를 쓰는 셸은 이미 OSC 133을 보내므로 설정 불필요

## 프로그램의 클립보드 복사 (OSC 52)

- vim (OSC 52 플러그인), tmux (`set -g set-clipboard on`) 등의 프로그램이 `ESC ] 52 ; c ; <base64> BEL`로 이 PC의 클립보드에 복사, SSH로 접속한 서버에서도 동작
- 약 768 KB까지, 더 길면 무시
- 쓰기만 가능: 클립보드 읽기 요청 (`?`)에는 응답하지 않음
- Preferences → Modern Terminal → Programs may copy text to the clipboard로 끄기

## 알림

- 탭의 프로그램이 보내는 BEL, `ESC ] 9 ; 내용 BEL` (iTerm2), `ESC ] 777 ; notify ; 제목 ; 내용 BEL` (rxvt, VTE) 처리
  - 예: 알림 채널을 `terminal_bell`로 둔 Claude Code가 입력을 기다릴 때
- 보이지 않는 탭에 표시, 그 탭을 보면 사라짐, Modern Terminal 뷰 자체가 가려져 있으면 뷰 탭 제목이 굵게 바뀜
- Eclipse 창이 활성이 아닐 때: 데스크톱 알림 (트레이 풍선, Windows에서는 토스트), 탭마다 5초에 한 번까지, 누르면 그 탭으로 이동
  - Preferences → Modern Terminal → Desktop notification으로 끄기
- 소리는 내지 않음, 소리 설정도 없음
- `ESC ] 9 ; <숫자> ; ...`는 ConEmu 명령 (9;4는 진행률)이라 무시, 내용과 함께 표시하는 탭 제목에서 제어·bidi·폭 0·구분 문자는 제거, 둘 다 256자까지

## SSH

- Ctrl+Alt+Shift+M (또는 뷰 툴바의 Open Modern Terminal...) → Choose terminal: SSH Terminal
  - 호스트, 사용자, 포트, 키 파일(선택), 타임아웃, keepalive 입력
- `~/.ssh/config`를 OpenSSH와 같이 읽음: 호스트에 `Host` 별칭 입력 가능, `HostName`, `User`, `Port`, `IdentityFile`, `ProxyJump`, `IdentityAgent` 사용
  - 사용자는 비워 둘 수 있음: config의 `User`, 없으면 로컬 로그인 이름
  - 포트 칸이 22면 config의 `Port`가 적용됨 (`-p` 없는 `ssh 별칭`과 같음), 다른 포트는 칸의 값 우선
  - `ProxyJump` (bastion, 여러 단계도 가능): 거쳐 가는 모든 호스트의 키를 직접 연결과 같이 `known_hosts`로 확인
- Saved Sessions (PuTTY 방식): 이름 입력 후 Save, 골라서 Load, 더블클릭하면 바로 접속, Delete는 세션과 저장된 비밀번호 삭제
- Start folder: 로그인 후 셸과 Files 뷰가 그 폴더에서 시작 (비우면 홈), SSH에 작업 폴더 요청이 없어 명령 `sh -c 'cd "$1"; exec "$SHELL" -l' sh '<폴더>'`로 로그인 셸을 그 폴더에서 실행 (csh 등 어떤 로그인 셸도, 없는 폴더면 오류 후 홈)
- Local forwards: 이 PC의 포트를 서버를 거쳐 전달 (`ssh -L`과 같음), `8080:localhost:80 5433:db:5432`면 여기의 `localhost:8080`이 서버의 80 포트로, `localhost:5433`이 서버에서 본 `db:5432`로 연결됨. 127.0.0.1에서만 열리고, 연결 시 터미널에 목록 표시 (사용 중인 포트는 알리고 나머지는 열림), 터미널을 닫으면 함께 닫힘
- SSH 터미널 컨텍스트 메뉴의 Edit Session...: 그 탭의 저장 세션 설정을 열어 다음 연결용으로 저장 (열린 터미널은 그대로)
- 인증: OpenSSH와 같은 순서로 시도
  - ssh-agent 먼저: config의 `IdentityAgent`, 없으면 `SSH_AUTH_SOCK`, 없으면 Windows에서는 Windows OpenSSH 에이전트 (`\\.\pipe\openssh-ssh-agent`), Pageant는 `IdentityAgent`에 그 named pipe 지정 (`pageant --openssh-config`가 그 줄을 만들어 줌, 창 메시지 방식만 있는 예전 Pageant는 미지원), `IdentityAgent none`이면 사용 안 함. 에이전트를 서버로 전달(forwarding)하지 않음
  - 키: 키 파일 칸, 다음 `~/.ssh/id_ed25519`, `id_ecdsa`, `id_rsa`, `~/.ssh/config`의 `IdentityFile`, 필요하면 암호(passphrase) 입력 창
  - 비밀번호, keyboard-interactive (일회용 코드 등)
- 비밀번호는 "Save password"를 체크했을 때만 저장, 저장 위치는 Eclipse Secure Storage뿐
- 호스트 키: OpenSSH와 같이 `~/.ssh/known_hosts`로 확인
  - 처음 보는 호스트: 지문(fingerprint)을 보여 주고, 수락하면 키 추가
  - 키가 바뀐 호스트: 연결 거부, 바뀐 것이 맞으면 `known_hosts`에서 이전 줄 삭제

## Files 뷰 (SFTP)

![SSH 탭과 같은 서버 폴더를 보여 주는 Files 뷰](docs/images/files.png)

- Window → Show View → Other... → Modern Terminal → Modern Terminal Files
- Modern Terminal에서 선택한 SSH 탭의 파일을 같은 연결로 표시: 다시 로그인하지 않음
- 위쪽 경로 칸: 폴더를 입력하고 Enter, 또는 목록에서 최근 폴더 선택 (클릭하면 바로 이동)
- 탐색, Upload... (바탕 화면에서 파일·폴더 끌어 놓기도 가능), Download..., New Folder..., Rename..., Delete
- 파일을 더블클릭하면 Eclipse 편집기로 열림, 저장하면 업로드
  - 연 뒤에 서버에서 파일이 바뀌었으면 덮어쓰기 전에 확인
  - 바이너리로 보이는 파일은 열기 전에 확인: 텍스트 편집기로 저장하면 손상될 수 있음
  - 원격 파일을 외부 프로그램으로 열지 않음
- 업로드는 임시 이름으로 쓴 뒤 원래 이름으로 바꿈: 취소하거나 연결이 끊겨도 원래 파일 유지
  - `posix-rename@openssh.com` 확장 필요 (OpenSSH는 지원), 없으면 그 자리에 씀
- 로컬 탭(cmd, PowerShell, Git Bash, WSL)을 고르면 로컬 폴더를 표시, WSL 탭은 해당 배포판의 파일
  - 탐색, 열기, New Folder..., Rename..., Delete 지원, Upload·Download는 SSH 전용
  - 삭제는 링크·junction 안으로 들어가지 않음

### 셸 폴더 따라가기 (OSC 7)

- 원격 셸이 현재 폴더를 알려 주면 `cd` 할 때마다 Files 뷰가 따라감
- 원격 셸에 아무것도 자동으로 넣지 않음: 서버의 셸 시작 파일에 아래 중 하나를 추가

bash (`~/.bashrc`):

```bash
# Modern Terminal: report the current folder (OSC 7) at every prompt
__mt_osc7() {
	local LC_ALL=C s=$PWD out= c i
	for ((i = 0; i < ${#s}; i++)); do
		c=${s:i:1}
		case $c in
		[-/._~A-Za-z0-9]) out+=$c ;;
		*) printf -v c '%%%02X' "'$c"; out+=$c ;;
		esac
	done
	printf '\e]7;file://%s%s\e\\' "$HOSTNAME" "$out"
}
PROMPT_COMMAND="__mt_osc7${PROMPT_COMMAND:+;$PROMPT_COMMAND}"
```

zsh (`~/.zshrc`):

```zsh
# Modern Terminal: report the current folder (OSC 7) at every prompt
__mt_osc7() {
	emulate -L zsh
	setopt extended_glob
	local LC_ALL=C
	printf '\e]7;file://%s%s\e\\' "$HOST" "${PWD//(#m)[^-\/._~A-Za-z0-9]/%${(l:2::0:)$(([##16]#MATCH))}}"
}
autoload -Uz add-zsh-hook
add-zsh-hook precmd __mt_osc7
```

- `vte.sh`가 이미 OSC 7을 보내는 시스템(Fedora 등)은 설정 불필요

## 빌드

```bash
ECLIPSE=/path/to/eclipse ./build.sh            # build/*.jar 생성, 단위 테스트 실행
ECLIPSE=/path/to/eclipse ./build.sh install    # $ECLIPSE/dropins 에 복사 (Eclipse 종료 상태에서)
ECLIPSE=/path/to/eclipse ./build.sh site       # build/site 에 p2 업데이트 사이트 생성
```

- JDK 21 이상, bash (WSL 가능)

## 출처와 라이선스

- [eclipse-platform/eclipse.platform](https://github.com/eclipse-platform/eclipse.platform)의 `terminal/` (ea81a95)을 fork
  - upstream에 제안한 PR 2894, 2899~2905, 2973, 2979의 변경과 이후 추가 기능 포함
- 패키지명은 `org.eclipse.terminal`에서 `io.github.insjang.terminal`로 변경
- Eclipse Public License 2.0, [LICENSE](LICENSE)와 [NOTICE](NOTICE) 참고
- 동봉한 `conpty.dll`, `OpenConsole.exe` (Windows x86_64, aarch64)는 Microsoft NuGet 패키지 Microsoft.Windows.Console.ConPTY 1.25.260930003 원본 그대로, MIT 라이선스 ([conpty-LICENSE.txt](bundles/io.github.insjang.terminal.connector.process/about_files/conpty-LICENSE.txt))

AI(Claude Code)의 도움을 받아 개발.
