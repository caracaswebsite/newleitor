// RFID Connection Management
class RFIDConnection {
  constructor() {
    this.isConnected = false;
    this.currentProtocol = 'ZIOTC';
    this.connectionTimeout = null;
    
    this.initializeElements();
    this.attachEventListeners();
    this.updatePasswordVisibility();
  }

  initializeElements() {
    // Connection elements
    this.connectBtn = document.getElementById('connect-btn');
    this.ipInput = document.getElementById('ip-address');
    this.passwordInput = document.getElementById('password');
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
      this.passwordInput.style.display = 'block';
      this.passwordInput.parentElement.style.display = 'block';
    } else {
      this.passwordInput.style.display = 'none';
      this.passwordInput.parentElement.style.display = 'none';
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

    const ipAddress = this.ipInput.value.trim();
    const password = this.passwordInput.value.trim();

    this.setConnecting(true);
    
    try {
      // Simulate connection process
      await this.simulateConnection(ipAddress, password);
      
      this.setConnected(true);
      this.updateReaderInfo(ipAddress);
      this.showSuccess(`Conectado ao leitor ${ipAddress}`);
      
    } catch (error) {
      this.setConnecting(false);
      this.showError(`Falha na conexão: ${error.message}`);
    }
  }

  disconnect() {
    this.setConnected(false);
    this.clearReaderInfo();
    this.showInfo('Desconectado do leitor');
  }

  async simulateConnection(ipAddress, password) {
    // Simulate network delay and potential failure
    await new Promise(resolve => setTimeout(resolve, 2000 + Math.random() * 2000));
    
    // Simulate connection failure for certain IPs (for demo)
    if (ipAddress.includes('invalid') || ipAddress.includes('error')) {
      throw new Error('Endereço IP inválido ou leitor não encontrado');
    }
    
    // Simulate password failure for ZIOTC
    if (this.currentProtocol === 'ZIOTC' && password === 'wrong') {
      throw new Error('Senha incorreta');
    }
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
      
      // Disable inputs when connected
      this.ipInput.disabled = true;
      this.passwordInput.disabled = true;
      this.ziotcRadio.disabled = true;
      this.llrpRadio.disabled = true;
      
      // Update info rows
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
      
      // Update info rows
      document.querySelectorAll('.info-row').forEach(row => {
        row.classList.remove('connected');
      });
    }
  }

  updateReaderInfo(ipAddress) {
    // Simulate reader information based on IP
    const readerModels = {
      'fxr90': { model: 'FX9600', firmware: '3.10.30', standard: 'GEN2' },
      'rfd40': { model: 'RFD40', firmware: '1.40.0', standard: 'GEN2' },
      'rfd85': { model: 'RFD8500', firmware: '2.30.1', standard: 'GEN2' },
      'default': { model: 'FX9600', firmware: '3.10.30', standard: 'GEN2' }
    };
    
    let readerInfo = readerModels.default;
    for (const [key, info] of Object.entries(readerModels)) {
      if (ipAddress.toLowerCase().includes(key)) {
        readerInfo = info;
        break;
      }
    }
    
    // Generate reader ID
    const readerId = `${Date.now().toString().slice(-8)}${Math.floor(Math.random() * 1000)}`;
    
    // Update UI
    this.readerIdValue.textContent = readerId;
    this.modelNameValue.textContent = readerInfo.model;
    this.commStandardValue.textContent = readerInfo.standard;
    this.firmwareVersionValue.textContent = readerInfo.firmware;
    this.rssiFilterValue.textContent = '-70 dBm';
    this.countryCodeValue.textContent = 'US';
    
    // Show/hide certain fields based on protocol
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
    // Create a simple toast notification
    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.textContent = message;
    
    // Add toast styles
    toast.style.cssText = `
      position: fixed;
      top: 80px;
      right: 20px;
      background: ${type === 'error' ? '#ef4444' : type === 'success' ? '#10b981' : '#0ea5e9'};
      color: white;
      padding: 12px 16px;
      border-radius: 8px;
      box-shadow: 0 4px 12px rgba(0,0,0,0.15);
      z-index: 1000;
      font-size: 14px;
      font-weight: 500;
      transform: translateX(100%);
      transition: transform 0.3s ease;
    `;
    
    document.body.appendChild(toast);
    
    // Animate in
    setTimeout(() => {
      toast.style.transform = 'translateX(0)';
    }, 100);
    
    // Remove after delay
    setTimeout(() => {
      toast.style.transform = 'translateX(100%)';
      setTimeout(() => {
        document.body.removeChild(toast);
      }, 300);
    }, 3000);
  }
}

// Initialize the RFID connection when the page loads
document.addEventListener('DOMContentLoaded', () => {
  new RFIDConnection();
});
