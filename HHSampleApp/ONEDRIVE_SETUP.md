# Configuração OneDrive para Sincronização RFID

## 📋 Funcionalidades Implementadas

✅ **Interface de Configuração OneDrive**
- Campos para token de acesso e caminho do arquivo
- Botão de teste de conexão
- Salvamento automático das configurações

✅ **Sincronização Automática**
- Leitura RFID → Gravação automática no OneDrive
- Formato: `data,hora,chip_rfid` (ex: `21082025,21:23:00,12221`)
- Status de sincronização em tempo real

✅ **Interface Atualizada**
- Botão "CONFIG" no header para acessar configurações
- Status OneDrive (Configurado/Não configurado)
- Status de sincronização (Online/Offline/Sincronizado/Erro)

## 🚀 Como Usar

### 1. Configurar OneDrive

1. **Abra o app RFID**
2. **Clique no botão "CONFIG"** no header roxo
3. **Configure os campos:**
   - **Token OneDrive**: Cole seu token de acesso
   - **Caminho do arquivo**: Ex: `/drive/items/pasta/dados_rfid.txt`
4. **Teste a conexão** clicando em "TESTAR CONEXÃO"
5. **Salve** clicando em "SALVAR CONFIG"

### 2. Obter Token OneDrive

Para obter o token de acesso:

1. **Acesse**: https://developer.microsoft.com/en-us/graph/graph-explorer
2. **Faça login** com sua conta Microsoft
3. **Autorize as permissões** necessárias
4. **Copie o token** de acesso gerado
5. **Cole no campo "Token OneDrive"** no app

### 3. Formato do Arquivo

O arquivo `.txt` será criado/atualizado automaticamente com o formato:

```
data,hora,chip_rfid
21082025,21:23:00,1234567890ABCDEF
21082025,21:23:15,FEDCBA0987654321
```

### 4. Status de Sincronização

- **🟢 Online/Configurado**: OneDrive configurado e funcionando
- **🔴 Offline/Não configurado**: OneDrive não configurado
- **🟡 Sincronizado**: Último RFID salvo com sucesso
- **🔴 Erro Sync**: Erro na sincronização (verificar token/conexão)

## 🔧 Configurações Técnicas

### Permissões Necessárias
- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`

### API OneDrive
- Endpoint: `https://graph.microsoft.com/v1.0`
- Método: PUT para upload de arquivo
- Autenticação: Bearer Token

### Arquivos Modificados
- `MainActivity.java` - Interface principal e lógica de sincronização
- `ConfigurationActivity.java` - Tela de configuração
- `OneDriveManager.java` - Gerenciador de API OneDrive
- `activity_main.xml` - Layout principal atualizado
- `activity_configuration.xml` - Layout de configuração
- `AndroidManifest.xml` - Permissões e activities

## 🛠️ Funcionamento

1. **Leitura RFID**: Quando um chip é detectado
2. **Formatação**: Data/hora atual + chip ID formatado
3. **Upload**: Dados enviados automaticamente para OneDrive
4. **Feedback**: Status atualizado na interface
5. **Histórico**: Dados acumulados no arquivo .txt

## ⚠️ Importante

- **Token de Segurança**: Mantenha seu token OneDrive seguro
- **Conexão**: Funciona apenas com conexão à internet
- **Arquivo**: O arquivo será criado automaticamente se não existir
- **Formato**: Não altere manualmente o formato do arquivo

## 🔄 Processo Automático

```
RFID Detectado → Formatar Dados → Upload OneDrive → Status Atualizado
     ↓                ↓               ↓              ↓
  12345678    →  21082025,21:23:00  →  .txt file  →  "Sincronizado"
```

**Resultado**: Cada chip lido é automaticamente gravado no arquivo OneDrive em tempo real!
