// RFID Connection Management - Based on ZIOTCSampleapp ConnectFragment
class RFIDConnection {
  constructor() {
    this.isConnected = false;
    this.currentProtocol = 'ZIOTC';
    this.connectionTimeout = null;
    this.mReader = null;
    
    this.initializeElements();
    this.attachEventListeners();
    this.updatePasswordVisibility();
    this.updateUI();
  }

  initializeElements() {
    // Connection elements
    this.connectBtn = document.getElementById('connect-btn');
    this.ipInput = document.getElementById('ip-address');
    this.passwordInput = document.getElementById('password');
    this.passwordGroup = document.getElementById('password-group');
    this.connectionStatus = document.getElementById('connection-status');
    
    // Protocol selection
    this.ziotcRadio = document.getElementById('ziotc');
    this.llrpRadio = document.getElementById('llrp');
    this.protocolOptions = document.querySelectorAll('.protocol-option');
    
    // Reader info elements
    this.statusValue = document.getElementById('status-value');
    this.readerIdValue = document.getElementById('reader-id-value');
    this.modelNameValue = document.getElementById('model-name-value');
    this.commStandardValue = document.getElementById('comm-standard-value');
    this.countryCodeValue = document.getElementById('country-code-value');
    this.firmwareVersionValue = document.getElementById('firmware-version-value');
    this.rssiFilterValue = document.getElementById('rssi-filter-value');
    this.sdkVersionValue = document.getElementById('sdk-version-value');
    
    // Info rows
    this.readerIdRow = document.getElementById('reader-id-row');
    this.countryCodeRow = document.getElementById('country-code-row');
    
    // Action buttons
    this.actionButtons = document.getElementById('action-buttons');
    this.inventoryBtn = document.getElementById('inventory-btn');
    this.tagSettingsBtn = document.getElementById('tag-settings-btn');
    this.capabilitiesBtn = document.getElementById('capabilities-btn');
  }

  attachEventListeners() {
    // Connect button
    this.connectBtn.addEventListener('click', () => this.toggleConnection());
    
    // Protocol selection
    this.ziotcRadio.addEventListener('change', () => this.onProtocolChange('ZIOTC'));
    this.llrpRadio.addEventListener('change', () => this.onProtocolChange('LLRP'));
    
    // Protocol option labels
    this.protocolOptions.forEach(option => {
      option.addEventListener('click', () => {
        const protocol = option.textContent.trim();
        if (protocol === 'ZIOTC') {
          this.ziotcRadio.checked = true;
          this.onProtocolChange('ZIOTC');
        } else {
          this.llrpRadio.checked = true;
          this.onProtocolChange('LLRP');
        }
      });
    });
    
    // Enter key handling
    this.ipInput.addEventListener('keypress', (e) => {
      if (e.key === 'Enter') this.toggleConnection();
    });
    
    this.passwordInput.addEventListener('keypress', (e) => {
      if (e.key === 'Enter') this.toggleConnection();
    });
    
    // Input validation
    this.ipInput.addEventListener('input', () => this.validateInputs());
    this.passwordInput.addEventListener('input', () => this.validateInputs());
    
    // Action buttons
    this.inventoryBtn?.addEventListener('click', () => this.showNotification('Funcionalidade Inventory em desenvolvimento', 'info'));
    this.tagSettingsBtn?.addEventListener('click', () => this.showNotification('Funcionalidade Tag Settings em desenvolvimento', 'info'));
    this.capabilitiesBtn?.addEventListener('click', () => this.showReaderCapabilities());
  }

  onProtocolChange(protocol) {
    this.currentProtocol = protocol;
    this.updatePasswordVisibility();
    this.updateProtocolUI();
    
    // If connected, disconnect when changing protocol
    if (this.isConnected) {
      this.disconnect();
    }
  }

  updateProtocolUI() {
    this.protocolOptions.forEach(option => {
      option.classList.remove('active');
      if (option.textContent.trim() === this.currentProtocol) {
        option.classList.add('active');
      }
    });
  }

  updatePasswordVisibility() {
    if (this.currentProtocol === 'ZIOTC') {
      this.passwordGroup.style.display = 'block';
    } else {
      this.passwordGroup.style.display = 'none';
    }
  }

  validateInputs() {
    const ipValid = this.ipInput.value.trim() !== '';
    const passwordValid = this.currentProtocol === 'LLRP' || this.passwordInput.value.trim() !== '';
    
    this.connectBtn.disabled = !ipValid || !passwordValid;
    return ipValid && passwordValid;
  }

  async toggleConnection() {
    if (this.isConnected) {
      this.disconnect();
    } else {
      await this.connect();
    }
  }

  async connect() {
    if (!this.validateInputs()) {
      this.showError('Por favor, preencha todos os campos obrigatórios');
      return;
    }

    const hostName = this.ipInput.value.trim();
    const password = this.passwordInput.value.trim();

    // Validate IP format
    if (hostName.isEmpty && hostName.isEmpty()) {
      this.ipInput.style.borderColor = '#ef4444';
      this.showError('Please enter valid IP');
      return;
    }

    // Validate password for ZIOTC
    if (this.currentProtocol === 'ZIOTC' && password.isEmpty && password.isEmpty()) {
      this.passwordInput.style.borderColor = '#ef4444';
      this.showError('Please enter valid password');
      return;
    }

    this.setConnecting(true);
    
    try {
      // Simulate connection process like Android ConnectFragment
      await this.simulateConnection(hostName, password);
      
      this.setConnected(true);
      this.updateReaderInfo(hostName);
      this.showSuccess(`Conectado ao leitor ${hostName} via ${this.currentProtocol}`);
      
      // Simulate onConnected callback
      this.onConnected();
      
    } catch (error) {
      this.setConnecting(false);
      this.showError(`Falha na conexão: ${error.message}`);
    }
  }

  disconnect() {
    try {
      // Simulate mReader.disconnect()
      this.mReader = null;
      this.setConnected(false);
      this.clearReaderInfo();
      this.showInfo('Desconectado do leitor');
    } catch (error) {
      this.showError('Erro ao desconectar');
    }
  }

  async simulateConnection(hostName, password) {
    // Simulate network delay and connection process
    await new Promise(resolve => setTimeout(resolve, 2000 + Math.random() * 2000));
    
    // Simulate connection failure scenarios
    if (hostName.includes('invalid') || hostName.includes('error')) {
      throw new Error('Endereço IP inválido ou leitor não encontrado');
    }
    
    if (this.currentProtocol === 'ZIOTC' && password === 'wrong') {
      throw new Error('Senha incorreta');
    }

    // Create simulated mReader object
    this.mReader = {
      isConnected: () => true,
      getHostName: () => hostName,
      ReaderCapabilities: {
        ReaderID: {
          getID: () => `${Date.now().toString().slice(-8)}${Math.floor(Math.random() * 1000)}`
        },
        getModelName: () => this.getModelFromIP(hostName),
        getFirwareVersion: () => this.getFirmwareFromIP(hostName),
        getSerialNumber: () => `SN${Math.floor(Math.random() * 1000000)}`
      }
    };
  }

  getModelFromIP(ip) {
    const models = {
      'fxr90': 'FX9600',
      'rfd40': 'RFD40',
      'rfd85': 'RFD8500',
      'fx7': 'FX7500'
    };
    
    for (const [key, model] of Object.entries(models)) {
      if (ip.toLowerCase().includes(key)) {
        return model;
      }
    }
    return 'FX9600'; // default
  }

  getFirmwareFromIP(ip) {
    const firmwares = {
      'fxr90': '3.10.30',
      'rfd40': '1.40.0',
      'rfd85': '2.30.1',
      'fx7': '2.8.5'
    };
    
    for (const [key, firmware] of Object.entries(firmwares)) {
      if (ip.toLowerCase().includes(key)) {
        return firmware;
      }
    }
    return '3.10.30'; // default
  }

  setConnecting(connecting) {
    if (connecting) {
      this.connectBtn.classList.add('loading', 'connecting');
      this.connectBtn.disabled = true;
      this.connectBtn.querySelector('.btn-text').textContent = 'Conectando...';
      this.statusValue.textContent = 'Conectando...';
      this.connectionStatus.textContent = 'Conectando';
      this.connectionStatus.classList.remove('connected');
    }
  }

  setConnected(connected) {
    this.isConnected = connected;
    
    if (connected) {
      this.connectBtn.classList.remove('loading', 'connecting');
      this.connectBtn.classList.add('connected');
      this.connectBtn.disabled = false;
      this.connectBtn.querySelector('.btn-text').textContent = 'Desconectar';
      this.statusValue.textContent = `Conectado via ${this.currentProtocol}`;
      this.connectionStatus.textContent = 'Conectado';
      this.connectionStatus.classList.add('connected');
      
      // Disable inputs when connected (like Android app)
      this.ipInput.disabled = true;
      this.passwordInput.disabled = true;
      this.ziotcRadio.disabled = true;
      this.llrpRadio.disabled = true;
      
      // Show action buttons
      this.actionButtons.classList.remove('hidden');
      
      // Update info rows style
      document.querySelectorAll('.info-row').forEach(row => {
        row.classList.add('connected');
      });
      
    } else {
      this.connectBtn.classList.remove('loading', 'connecting', 'connected');
      this.connectBtn.disabled = false;
      this.connectBtn.querySelector('.btn-text').textContent = 'Conectar';
      this.statusValue.textContent = 'Não conectado';
      this.connectionStatus.textContent = 'Desconectado';
      this.connectionStatus.classList.remove('connected');
      
      // Enable inputs when disconnected
      this.ipInput.disabled = false;
      this.passwordInput.disabled = false;
      this.ziotcRadio.disabled = false;
      this.llrpRadio.disabled = false;
      
      // Hide action buttons
      this.actionButtons.classList.add('hidden');
      
      // Update info rows style
      document.querySelectorAll('.info-row').forEach(row => {
        row.classList.remove('connected');
      });
    }
  }

  updateReaderInfo(hostName) {
    if (!this.mReader) return;

    // Update UI with reader information (like Android updateUI())
    this.readerIdValue.textContent = this.mReader.ReaderCapabilities.ReaderID.getID();
    this.modelNameValue.textContent = this.mReader.ReaderCapabilities.getModelName();
    this.commStandardValue.textContent = 'GEN2';
    this.firmwareVersionValue.textContent = this.mReader.ReaderCapabilities.getFirwareVersion();
    this.rssiFilterValue.textContent = '-70 dBm';
    this.countryCodeValue.textContent = 'US';
    
    // Show/hide fields based on protocol (like Android)
    if (this.currentProtocol === 'ZIOTC') {
      this.readerIdRow.classList.remove('hidden');
      this.countryCodeRow.classList.remove('hidden');
    } else {
      this.readerIdRow.classList.add('hidden');
      this.countryCodeRow.classList.add('hidden');
    }
  }

  clearReaderInfo() {
    this.readerIdValue.textContent = '-';
    this.modelNameValue.textContent = '-';
    this.commStandardValue.textContent = '-';
    this.firmwareVersionValue.textContent = '-';
    this.rssiFilterValue.textContent = '-';
    this.countryCodeValue.textContent = '-';
    
    this.readerIdRow.classList.add('hidden');
    this.countryCodeRow.classList.add('hidden');
  }

  updateUI() {
    // Initial UI setup (like Android onViewCreated)
    this.validateInputs();
  }

  onConnected() {
    // Callback when connection is successful (like Android ReaderConnection interface)
    console.log('Reader connected successfully');
  }

  showReaderCapabilities() {
    if (!this.mReader || !this.mReader.isConnected()) {
      this.showError('Reader não conectado');
      return;
    }

    const capabilities = `
      Reader ID: ${this.mReader.ReaderCapabilities.ReaderID.getID()}
      Model: ${this.mReader.ReaderCapabilities.getModelName()}
      Serial: ${this.mReader.ReaderCapabilities.getSerialNumber()}
      Firmware: ${this.mReader.ReaderCapabilities.getFirwareVersion()}
      Protocol: ${this.currentProtocol}
    `;
    
    this.showInfo(capabilities);
  }

  showError(message) {
    this.showNotification(message, 'error');
  }

  showSuccess(message) {
    this.showNotification(message, 'success');
  }

  showInfo(message) {
    this.showNotification(message, 'info');
  }

  showNotification(message, type) {
    // Create toast notification (like Android Snackbar)
    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.textContent = message;
    
    document.body.appendChild(toast);
    
    // Animate in
    setTimeout(() => {
      toast.style.transform = 'translateX(0)';
    }, 100);
    
    // Remove after delay
    setTimeout(() => {
      toast.style.transform = 'translateX(100%)';
      setTimeout(() => {
        if (document.body.contains(toast)) {
          document.body.removeChild(toast);
        }
      }, 300);
    }, 3000);
  }
}

// Initialize when DOM is ready (like Android onViewCreated)
document.addEventListener('DOMContentLoaded', () => {
  new RFIDConnection();
});
