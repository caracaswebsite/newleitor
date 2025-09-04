/**
 * ConnectFragment JavaScript Implementation
 * Baseado no código Android: ZIOTCSampleapp/ZIOTC-SampleApp/app/src/main/java/com/sample/api3transport/ui/Connect/ConnectFragment.java
 * Mantém todas as funcionalidades e estruturas originais
 */

class ConnectFragment {
  constructor() {
    // Variáveis equivalentes ao Android
    this.mReader = null;
    this.hostName = '';
    this.password = '';
    this.ProtocolType = 'ZIOTC';
    this.ZIOTCport = 14444;
    this.LLRPport = 5084;
    this.timeoutMilliSeconds = 5000;
    this.isZIOTC = true;
    this.status = "Connected";
    
    this.initializeElements();
    this.setupEventListeners();
    this.initializeUI();
  }

  initializeElements() {
    // Elementos da interface
    this.connectBtn = document.getElementById('connect-btn');
    this.ipInput = document.getElementById('ip-address');
    this.passwordInput = document.getElementById('password');
    this.passwordGroup = document.getElementById('password-group');
    this.connectionStatus = document.getElementById('connection-status');
    
    // Protocol selection
    this.ziotcRadio = document.getElementById('ziotc');
    this.llrpRadio = document.getElementById('llrp');
    this.protocolOptions = document.querySelectorAll('.protocol-option');
    
    // Reader info (equivalente aos TextViews do Android)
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
    
    // Navigation menu
    this.navigationMenu = document.getElementById('navigation-menu');
    this.menuItems = document.querySelectorAll('.menu-item');
  }

  setupEventListeners() {
    // Connect button (equivalente ao Android onClick)
    this.connectBtn.addEventListener('click', () => {
      this.onConnectButtonClick();
    });

    // Protocol selection (equivalente ao Android OnCheckedChangeListener)
    this.ziotcRadio.addEventListener('change', () => {
      if (this.ziotcRadio.checked) {
        this.onProtocolChanged('ZIOTC');
      }
    });

    this.llrpRadio.addEventListener('change', () => {
      if (this.llrpRadio.checked) {
        this.onProtocolChanged('LLRP');
      }
    });

    // Protocol option labels
    this.protocolOptions.forEach(option => {
      option.addEventListener('click', () => {
        const protocol = option.textContent.trim();
        if (protocol === 'ZIOTC') {
          this.ziotcRadio.checked = true;
          this.onProtocolChanged('ZIOTC');
        } else {
          this.llrpRadio.checked = true;
          this.onProtocolChanged('LLRP');
        }
      });
    });

    // Enter key handling
    this.ipInput.addEventListener('keypress', (e) => {
      if (e.key === 'Enter') this.onConnectButtonClick();
    });

    this.passwordInput.addEventListener('keypress', (e) => {
      if (e.key === 'Enter') this.onConnectButtonClick();
    });

    // Input validation
    this.ipInput.addEventListener('input', () => this.validateInputs());
    this.passwordInput.addEventListener('input', () => this.validateInputs());

    // Menu items navigation
    this.menuItems.forEach(item => {
      item.addEventListener('click', () => {
        const nav = item.getAttribute('data-nav');
        this.navigateToFragment(nav);
      });
    });
  }

  initializeUI() {
    // Inicialização equivalente ao Android onViewCreated()
    this.ipInput.value = "fxr90-a24194.zebra.lan"; // Equivalente ao setText() do Android
    this.sdkVersionValue.textContent = "3.0.4.192"; // BuildConfig.VERSION_NAME
    this.updatePasswordVisibility();
    this.updateUI();
  }

  // Equivalente ao Android OnCheckedChangeListener
  onProtocolChanged(protocol) {
    console.log(`Protocol changed to: ${protocol}`); // Equivalente ao Log.d() do Android
    this.ProtocolType = protocol;
    this.isZIOTC = (protocol === 'ZIOTC');
    
    // Disconnect if already connected when changing protocol
    if (this.mReader && this.mReader.isConnected()) {
      console.log("Protocol changed, disconnecting current reader");
      this.disconnect();
    }
    
    this.updatePasswordVisibility();
    this.updateProtocolUI();
  }

  updatePasswordVisibility() {
    // Equivalente ao setVisibility() do Android
    if (this.isZIOTC) {
      this.passwordGroup.style.display = 'block';
    } else {
      this.passwordGroup.style.display = 'none';
    }
  }

  updateProtocolUI() {
    this.protocolOptions.forEach(option => {
      option.classList.remove('active');
      if (option.textContent.trim() === this.ProtocolType) {
        option.classList.add('active');
      }
    });
  }

  // Equivalente ao Android onClick do button_connect
  onConnectButtonClick() {
    if (this.mReader != null && this.mReader.isConnected()) {
      // Disconnect
      try {
        this.mReader.disconnect();
        this.mReader = null;
        this.updateUI();
      } catch (error) {
        console.error("Disconnect error:", error);
        this.showSnackbar("Erro ao desconectar", "error");
      }
    } else {
      // Connect
      this.hostName = this.ipInput.value.trim();
      
      // Validação equivalente ao Android
      if (this.hostName === '') {
        this.ipInput.classList.add('error');
        this.showSnackbar("Please enter valid IP", "error");
        return;
      }
      
      if (this.ProtocolType === "ZIOTC") {
        this.password = this.passwordInput.value.trim();
        if (this.password === '') {
          this.passwordInput.classList.add('error');
          this.showSnackbar("Please enter valid password", "error");
          return;
        }
      }
      
      this.connect();
    }
  }

  // Equivalente ao método connect() do Android
  async connect() {
    this.showSnackbar("connecting...", "info");
    this.setConnectingState(true);
    
    try {
      // Simula a criação do RFIDReader como no Android
      await this.createRFIDReader();
      
      // Simula o mReader.connect() do Android
      await this.performConnection();
      
      this.status = "Connected";
      this.onConnected(); // Simula callback ReaderConnection.onConnected()
      this.updateUI();
      this.showSnackbar(`Connected to: ${this.hostName}`, "success");
      
    } catch (error) {
      console.error("Connection failed:", error);
      this.status = "Connection failed";
      this.mReader = null;
      this.showSnackbar(`Connection failed: ${error.message}`, "error");
      this.setConnectingState(false);
    }
  }

  // Simula a criação do RFIDReader do Android
  async createRFIDReader() {
    return new Promise((resolve, reject) => {
      setTimeout(() => {
        try {
          if (this.ProtocolType === "ZIOTC") {
            // Equivalente: mReader = new RFIDReader(hostName, ZIOTCport, timeoutMilliSeconds, "ZIOTC", "ZIOTC");
            this.mReader = this.createMockReader("ZIOTC");
            this.mReader.setPassword(this.password);
            this.mReader.secureConnection(false);
          } else if (this.ProtocolType === "LLRP") {
            // Equivalente: mReader = new RFIDReader(hostName, LLRPport, 5000);
            this.mReader = this.createMockReader("LLRP");
          }
          resolve();
        } catch (error) {
          reject(error);
        }
      }, 1000);
    });
  }

  // Simula a conexão do Android mReader.connect()
  async performConnection() {
    return new Promise((resolve, reject) => {
      setTimeout(() => {
        // Simula falhas de conexão para teste
        if (this.hostName.includes('invalid') || this.hostName.includes('error')) {
          reject(new Error('Invalid IP or reader not found'));
          return;
        }
        
        if (this.ProtocolType === 'ZIOTC' && this.password === 'wrong') {
          reject(new Error('Invalid password'));
          return;
        }
        
        // Simula conexão bem-sucedida
        this.mReader.connected = true;
        resolve();
      }, 2000);
    });
  }

  // Cria um objeto mock que simula o RFIDReader do Android
  createMockReader(protocol) {
    const readerId = `${Date.now().toString().slice(-8)}${Math.floor(Math.random() * 1000)}`;
    
    return {
      connected: false,
      protocol: protocol,
      hostName: this.hostName,
      password: '',
      
      isConnected: function() {
        return this.connected;
      },
      
      getHostName: function() {
        return this.hostName;
      },
      
      setPassword: function(pwd) {
        this.password = pwd;
      },
      
      secureConnection: function(secure) {
        this.secure = secure;
      },
      
      disconnect: function() {
        this.connected = false;
      },
      
      // Simula ReaderCapabilities do Android
      ReaderCapabilities: {
        ReaderID: {
          getID: () => readerId
        },
        getModelName: () => this.getModelFromHostName(this.hostName),
        getFirwareVersion: () => this.getFirmwareFromHostName(this.hostName),
        getSerialNumber: () => `SN${Math.floor(Math.random() * 1000000)}`
      }
    };
  }

  getModelFromHostName(hostName) {
    const models = {
      'fxr90': 'FX9600',
      'rfd40': 'RFD40',
      'rfd85': 'RFD8500',
      'fx7': 'FX7500'
    };
    
    for (const [key, model] of Object.entries(models)) {
      if (hostName.toLowerCase().includes(key)) {
        return model;
      }
    }
    return 'FX9600';
  }

  getFirmwareFromHostName(hostName) {
    const firmwares = {
      'fxr90': '3.10.30',
      'rfd40': '1.40.0',
      'rfd85': '2.30.1',
      'fx7': '2.8.5'
    };
    
    for (const [key, firmware] of Object.entries(firmwares)) {
      if (hostName.toLowerCase().includes(key)) {
        return firmware;
      }
    }
    return '3.10.30';
  }

  disconnect() {
    if (this.mReader) {
      this.mReader.disconnect();
      this.mReader = null;
    }
    this.updateUI();
    this.showSnackbar("Disconnected", "info");
  }

  // Equivalente ao callback ReaderConnection.onConnected() do Android
  onConnected() {
    console.log("Reader connected successfully");
    // Aqui poderia chamar callbacks ou atualizar outras partes da aplicação
  }

  // Equivalente ao método updateUI() do Android
  updateUI() {
    if (this.mReader != null && this.mReader.isConnected()) {
      // Connected state
      this.connectBtn.classList.remove('loading', 'connecting');
      this.connectBtn.classList.add('connected');
      this.connectBtn.querySelector('.btn-text').textContent = 'Disconnect';
      this.connectBtn.disabled = false;
      
      // Equivalente aos setText() do Android
      this.statusValue.textContent = `Connected to: ${this.mReader.getHostName()}`;
      this.readerIdValue.textContent = this.mReader.ReaderCapabilities.ReaderID.getID();
      this.modelNameValue.textContent = this.mReader.ReaderCapabilities.getModelName();
      this.firmwareVersionValue.textContent = this.mReader.ReaderCapabilities.getFirwareVersion();
      this.commStandardValue.textContent = 'GEN2';
      this.rssiFilterValue.textContent = '-70 dBm';
      this.countryCodeValue.textContent = 'US';
      
      // Update connection status
      this.connectionStatus.textContent = 'Conectado';
      this.connectionStatus.classList.add('connected');
      
      // Show/hide fields based on protocol
      if (this.ProtocolType === 'ZIOTC') {
        this.readerIdRow.classList.remove('hidden');
        this.countryCodeRow.classList.remove('hidden');
      }
      
      // Show navigation menu
      this.navigationMenu.classList.remove('hidden');
      
      // Disable inputs when connected
      this.ipInput.disabled = true;
      this.passwordInput.disabled = true;
      this.ziotcRadio.disabled = true;
      this.llrpRadio.disabled = true;
      
      // Update info rows style
      document.querySelectorAll('.info-row').forEach(row => {
        row.classList.add('connected');
      });
      
    } else {
      // Disconnected state
      this.connectBtn.classList.remove('loading', 'connecting', 'connected');
      this.connectBtn.querySelector('.btn-text').textContent = 'Connect';
      this.connectBtn.disabled = false;
      
      // Clear reader info
      this.statusValue.textContent = 'Not Connected';
      this.readerIdValue.textContent = '-';
      this.modelNameValue.textContent = '-';
      this.firmwareVersionValue.textContent = '-';
      this.commStandardValue.textContent = '-';
      this.rssiFilterValue.textContent = '-';
      this.countryCodeValue.textContent = '-';
      
      // Update connection status
      this.connectionStatus.textContent = 'Desconectado';
      this.connectionStatus.classList.remove('connected');
      
      // Hide conditional fields
      this.readerIdRow.classList.add('hidden');
      this.countryCodeRow.classList.add('hidden');
      
      // Hide navigation menu
      this.navigationMenu.classList.add('hidden');
      
      // Enable inputs when disconnected
      this.ipInput.disabled = false;
      this.passwordInput.disabled = false;
      this.ziotcRadio.disabled = false;
      this.llrpRadio.disabled = false;
      
      // Update info rows style
      document.querySelectorAll('.info-row').forEach(row => {
        row.classList.remove('connected');
      });
    }
    
    this.validateInputs();
  }

  setConnectingState(connecting) {
    if (connecting) {
      this.connectBtn.classList.add('loading', 'connecting');
      this.connectBtn.disabled = true;
      this.connectBtn.querySelector('.btn-text').textContent = 'Connecting...';
      this.statusValue.textContent = 'Connecting...';
      this.connectionStatus.textContent = 'Conectando';
    }
  }

  validateInputs() {
    const ipValid = this.ipInput.value.trim() !== '';
    const passwordValid = this.ProtocolType === 'LLRP' || this.passwordInput.value.trim() !== '';
    
    this.connectBtn.disabled = !ipValid || !passwordValid || (this.mReader && this.mReader.isConnected()) || this.connectBtn.classList.contains('loading');
    
    // Remove error styling
    this.ipInput.classList.remove('error');
    this.passwordInput.classList.remove('error');
  }

  // Equivalente ao Snackbar.make() do Android
  showSnackbar(message, type = 'info') {
    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.textContent = message;
    
    document.body.appendChild(toast);
    
    setTimeout(() => {
      toast.style.transform = 'translateX(0)';
    }, 100);
    
    setTimeout(() => {
      toast.style.transform = 'translateX(100%)';
      setTimeout(() => {
        if (document.body.contains(toast)) {
          document.body.removeChild(toast);
        }
      }, 300);
    }, 3000);
  }

  // Simula navegação para outros fragments
  navigateToFragment(nav) {
    this.showSnackbar(`Navegando para: ${nav.replace('-', ' ')}`, 'info');
    // Aqui poderia implementar roteamento real ou chamar APIs específicas
    console.log(`Navigate to: ${nav}`);
  }
}

// Inicialização equivalente ao Android onCreate/onViewCreated
document.addEventListener('DOMContentLoaded', () => {
  new ConnectFragment();
});
