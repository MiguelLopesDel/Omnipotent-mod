# Guia de Boas Práticas — Git Profissional

Este documento define o workflow Git para o projeto **Omnipotent Mod**, com múltiplas versões de Minecraft (1.12.2, 1.20.1).

---

## 1. Estratégia de Branches

```
master (ou main)
├── version/1.12.2        ← arquivo, versão estável legada
├── version/1.20.1        ← branch ativa de desenvolvimento
├── feat/<feature-name>   ← branches temporárias de feature
├── fix/<bug-description> ← branches temporárias de correção
└── exp/<experiment>      ← branches experimentais (podem ser descartadas)
```

### Regras

| Branch | Propósito | Deploy? |
|---|---|---|
| `master` | Código mais recente e estável (pode apontar pra qualquer versão) | ✅ Produção |
| `version/X.Y.Z` | Desenvolvimento de uma versão específica do Minecraft | ✅ Compila |
| `feat/*` | Feature nova; mergeia em `version/X.Y.Z` | ❌ |
| `fix/*` | Correção de bug; mergeia em `version/X.Y.Z` | ❌ |
| `exp/*` | Experimento; pode nunca mergear | ❌ |

> **IMPORTANTE:** Nunca faça commits diretamente em `master`. Sempre trabalhe em `version/X.Y.Z` ou em branches de feature.

---

## 2. Quando Fazer Commit

### ✅ Commitar AGORA

- **Compila e não quebra**: Cada commit deve compilar (`./gradlew build` passa)
- **Unidade lógica**: Um commit = uma mudança coerente
  - "Implementar sistema de mixin" ✅
  - "Adicionar KaiaWrapper + refatorar Kaia.java" ✅
  - "Corrigir textura e path dos assets" ✅
  - "várias coisas" ❌ (genérico demais)
- **Checkpoint de segurança**: Antes de uma mudança grande e arriscada
- **Fim de sessão**: Commite antes de parar de trabalhar

### ❌ NÃO commitar ainda

- Código que não compila
- Metade de uma feature (exceto se fizer checkpoint antes de parte arriscada)
- Arquivos de build gerados (`build/`, `.gradle/`, `run/`)
- A cada 2 minutos (commits triviais poluem o log)
- Arquivos de IDE (`.idea/`, `.vscode/`, `*.iml`)

### Regra de ouro

> **Commits são pontos de restauração.** Se você precisar voltar atrás, o commit anterior deve compilar e funcionar.

---

## 3. Mensagens de Commit

### Formato

```
<tipo>: <resumo imperativo curto>
```

Tipos de commit:

| Tipo | Quando usar |
|---|---|
| `feat` | Nova funcionalidade |
| `fix` | Correção de bug |
| `refactor` | Reorganização de código sem mudar comportamento |
| `chore` | Build, dependências, configuração |
| `docs` | Documentação |
| `wip` | Work-in-progress (checkpoint temporário) |

### Exemplos

```
feat: portar sistema de mixin para 1.20.1 com 4 mixins core

MixinEntity — UUID lock, void protection, kill() block
MixinPlayer — die/hurt cancelado, counter-attack, Kaia indropável
MixinLivingEntity — bloqueia efeitos na blacklist
MixinServerPlayer — cancela death sequence completo no servidor
```

```
refactor: migrar acesso NBT direto para KaiaWrapper tipado
```

```
chore: ativar mixin no build.gradle, adicionar annotation processor
```

### NÃO faça isso

```
fix: corrigir bug           ← qual bug?
wip                         ← sem contexto
asdfasdf                    ← inútil
varias alterações           ← genérico
Co-Authored-By: ...         ← NUNCA incluir (regra do projeto)
```

---

## 4. O que Versionar e o que Ignorar

### ✅ Versionar (commitar)

```
src/                          ← todo código fonte
build.gradle                  ← script de build
gradle.properties             ← versões e configurações
gradle/scripts/               ← scripts auxiliares do Gradle
gradle/wrapper/               ← Gradle wrapper (gradle-wrapper.jar e .properties)
gradlew / gradlew.bat         ← scripts wrapper
settings.gradle               ← configuração do projeto Gradle
.gitattributes                ← consistência de line endings
.gitignore                    ← regras de ignore
```

### ❌ NÃO versionar (ignorar)

```
build/                        ← output do build
.gradle/                      ← cache do Gradle
.idea/                        ← IDE IntelliJ
*.iml                         ← módulo IntelliJ
.vscode/                      ← IDE VS Code
run/                          ← diretório de execução do Minecraft
logs/                         ← logs do jogo
*.log                         ← arquivos de log
out/                          ← output da IDE
bin/                          ← binários compilados
```

---

## 5. `.gitignore` Recomendado

```gitignore
# Gradle
build/
.gradle/
!gradle/wrapper/gradle-wrapper.jar

# IDE
.idea/
*.iml
.vscode/
*.swp

# Minecraft runtime
run/
logs/
*.log
crash-reports/

# OS
.DS_Store
Thumbs.db

# Build artifacts
out/
bin/
```

---

## 6. Fluxo de Trabalho Diário

### Iniciar o dia

```bash
git checkout version/1.20.1
git pull origin version/1.20.1   # (se houver remote)
./gradlew build                    # confirmar que compila
```

### Durante o trabalho

```bash
# Criar branch de feature (opcional, para mudanças grandes)
git checkout -b feat/nova-feature

# Trabalhar, testar, compilar...

# Commitar quando pronta uma unidade lógica
git add -A                         # ou git add <arquivos específicos>
git status                         # revisar o que vai commitar
git commit -m "feat: descrição clara"
```

### Antes de encerrar

```bash
./gradlew build                    # ÚLTIMO build passa?
git status                         # Algo não commitado?
git log --oneline -5               # Rever os commits do dia
```

---

## 7. Quando Fazer Merge

- **Feature completa**: `feat/*` → `version/1.20.1`
- **Bug corrigido**: `fix/*` → `version/1.20.1`
- **Versão estável**: `version/1.20.1` → `master` (release)

### Antes do merge, verifique

```bash
./gradlew build     # build passa
./gradlew test      # testes passam (se houver)
git log --oneline   # commits estão limpos e descritivos
```

---

## 8. Resumo Rápido

| Situação | Comando |
|---|---|
| Começar feature | `git checkout -b feat/nome version/1.20.1` |
| Commitar | `git add -A && git commit -m "tipo: resumo"` |
| Ver histórico | `git log --oneline --graph` |
| Ver mudanças | `git diff` / `git status` |
| Voltar arquivo | `git checkout -- arquivo.java` |
| Desfazer último commit (mantém mudanças) | `git reset --soft HEAD~1` |
| Salvar trabalho sujo (stash) | `git stash` |
| Recuperar stash | `git stash pop` |

---

## 9. Checklists

### Checklist de Commit ✅

- [ ] O código compila? (`./gradlew build`)
- [ ] O commit é uma unidade lógica coerente?
- [ ] A mensagem segue o formato `tipo: resumo`?
- [ ] Não tem `Co-Authored-By`?
- [ ] Não tem arquivos de build/IDE no stage?
- [ ] Eu testei manualmente (se aplicável)?

### Checklist de Feature ✅

- [ ] Todos os commits estão com mensagens descritivas?
- [ ] O build passa sem warnings?
- [ ] A feature funciona no jogo?
- [ ] Dei squash em commits WIP (se houver)?
- [ ] O diff final faz sentido lendo de cima a baixo?

---

> **Princípio fundamental:** O histórico do Git é a história do seu projeto. Faça ela ser legível.
