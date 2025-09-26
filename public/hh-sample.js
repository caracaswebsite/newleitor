/**
 * HHSampleApp JavaScript Implementation
 * Baseado no código Android: HHSampleApp/app/src/main/java/com/zebra/rfid/demo/sdksample/MainActivity.java
 * Simula todas as funcionalidades da interface Android
 */

class HHSampleApp {
  constructor() {
    // Variáveis equivalentes ao Android
    this.rfidHandler = null;
    this.isInventoryRunning = false;
    this.isScanning = false;
    this.tagCount = 0;
    this.connectedReader = null;
    this.scannerInitialized = false;
    
    this.initializeElements();
    this.setupEventListeners();
    this.initializeUI();
    this.initializeRFIDHandler();
  }

  initializeElements() {
    // Elementos da interface (equivalente ao findViewById do Android)
    this.rfidStatus = document.getElementById('rfid-status');
    this.scanBtn = document.getElementById('scan-btn');
    this.scanResult = document.getElementById('scan-result');
    this.startInventoryBtn = document.getElementById('start-inventory-btn');
    this.stopInventoryBtn = document.getElementById('stop-inventory-btn');
    this.testFunctionBtn = document.getElementById('test-function-btn');
    this.dataOutput = document.getElementById('data-output');
    this.connectionStatus = document.getElementById('connection-status');
    this.batteryStatus = document.getElementById('battery-status');
  }

  setupEventListeners() {
    // Scan button (equivalente ao onClick="scanCode" do Android)
    if (this.scanBtn) {
      this.scanBtn.addEventListener('click', () => {
        this.scanCode();
      });
    }

    // Start Inventory (equivalente ao onClick="StartInventory" do Android)
    if (this.startInventoryBtn) {
      this.startInventoryBtn.addEventListener('click', () => {
        this.startInventory();
      });
    }

    // Stop Inventory (equivalente ao onClick="StopInventory" do Android)
    if (this.stopInventoryBtn) {
      this.stopInventoryBtn.addEventListener('click', () => {
        this.stopInventory();
      });
    }

    // Test Function (equivalente ao onClick="testFunction" do Android)
    if (this.testFunctionBtn) {
      this.testFunctionBtn.addEventListener('click', () => {
        this.testFunction();
      });
    }
  }

  // Inicialização da interface
  initializeUI() {
    this.updateRFIDStatus("Aguardando inicialização...");
    if (this.scanResult) this.scanResult.textContent = "";
    this.dataOutput.innerHTML = "";
    this.appendToDataOutput(`[${this.getCurrentTime()}] === SISTEMA INICIADO ===`, 'system');
  }

  // Equivalente ao onCreate() do Android
  initializeRFIDHandler() {
    console.log("Initializing RFID Handler...");

    // Estado inicial
    this.updateRFIDStatus("Inicializando SDK...");
    this.disableButtons();

    // Simula a inicialização do RFIDHandler
    setTimeout(() => {
      this.simulateRFIDConnection();
    }, 1000);
  }

  // Simula a conexão automática do RFID (como no Android)
  simulateRFIDConnection() {
    this.updateRFIDStatus("Procurando leitores disponíveis...");
    
    setTimeout(() => {
      // Simula conexão bem-sucedida
      this.connectedReader = {
        name: "RFD40+_212735201D0086", // Nome do leitor como no Android
        connected: true,
        model: "RFD40",
        firmware: "1.40.0"
      };
      
      this.updateRFIDStatus(`Conectado: ${this.connectedReader.name}`);
      this.connectionStatus.textContent = "Conectado";
      this.connectionStatus.style.background = "#10B981";
      
      this.showToast("RFID Reader conectado com sucesso!", "success");
      
      // Habilita os botões após conexão
      this.enableButtons();

      // Simula nível de bateria inicial e atualizações periódicas
      this.currentBattery = Math.floor(60 + Math.random() * 30);
      this.updateBatteryUI(this.currentBattery);
      this.batteryInterval = setInterval(() => {
        if (this.currentBattery > 5) {
          if (Math.random() < 0.3) this.currentBattery -= 1;
          this.updateBatteryUI(this.currentBattery);
        }
      }, 30000);
    }, 2000);
  }

  // Equivalente ao método scanCode() do Android
  scanCode() {
    if (this.isScanning) {
      this.stopScan();
      return;
    }

    if (!this.connectedReader || !this.connectedReader.connected) {
      this.showToast("Leitor RFID não conectado", "error");
      return;
    }

    this.isScanning = true;
    if (this.scanBtn) {
      this.scanBtn.classList.add('scanning', 'loading');
      this.scanBtn.querySelector('.btn-text').textContent = 'SCANNING...';
      this.scanBtn.disabled = true;
    }

    if (this.scanResult) this.scanResult.textContent = "Scanning...";

    // Simula o scan de código de barras
    setTimeout(() => {
      const barcodeData = this.generateRandomBarcode();
      this.onBarcodeScanned(barcodeData);
    }, 2000 + Math.random() * 2000);
  }

  stopScan() {
    this.isScanning = false;
    if (this.scanBtn) {
      this.scanBtn.classList.remove('scanning', 'loading');
      this.scanBtn.querySelector('.btn-text').textContent = 'SCAN';
      this.scanBtn.disabled = false;
    }
    if (this.scanResult) this.scanResult.textContent = "";
  }

  // Simula o evento de barcode scaneado (equivalente ao dcssdkEventBarcode do Android)
  onBarcodeScanned(barcodeData) {
    console.log(`Barcode scanned: ${barcodeData}`);
    
    if (this.scanResult) this.scanResult.textContent = `Código: ${barcodeData}`;
    this.appendToDataOutput(`[${this.getCurrentTime()}] BARCODE: ${barcodeData}`, 'barcode');
    
    this.stopScan();
    this.showToast(`Código escaneado: ${barcodeData}`, "success");
  }

  // Equivalente ao método StartInventory() do Android
  startInventory() {
    if (!this.connectedReader || !this.connectedReader.connected) {
      this.showToast("Leitor RFID não conectado", "error");
      return;
    }

    if (this.isInventoryRunning) {
      this.showToast("Inventory já está em execução", "info");
      return;
    }

    this.isInventoryRunning = true;
    this.tagCount = 0;
    
    // Atualiza UI dos botões
    this.startInventoryBtn.classList.add('active');
    this.startInventoryBtn.disabled = true;
    this.stopInventoryBtn.classList.remove('stop');
    this.stopInventoryBtn.disabled = false;
    
    this.updateRFIDStatus("Inventory iniciado - Procurando tags...");
    this.appendToDataOutput(`[${this.getCurrentTime()}] === INVENTORY INICIADO ===`, 'system');
    
    this.showToast("Inventory iniciado", "success");
    
    // Simula a leitura contínua de tags
    this.startTagSimulation();
  }

  // Equivalente ao método StopInventory() do Android
  stopInventory() {
    if (!this.isInventoryRunning) {
      this.showToast("Inventory não está em execução", "info");
      return;
    }

    this.isInventoryRunning = false;
    
    // Atualiza UI dos botões
    this.startInventoryBtn.classList.remove('active');
    this.startInventoryBtn.disabled = false;
    this.stopInventoryBtn.classList.add('stop');
    this.stopInventoryBtn.disabled = true;
    
    this.updateRFIDStatus(`Inventory parado. ${this.tagCount} tags encontradas.`);
    this.appendToDataOutput(`[${this.getCurrentTime()}] === INVENTORY PARADO === Total: ${this.tagCount} tags`, 'system');
    
    this.showToast(`Inventory parado. ${this.tagCount} tags encontradas.`, "info");
    
    // Para a simulação de tags
    if (this.tagSimulationInterval) {
      clearInterval(this.tagSimulationInterval);
    }
  }

  // Simula a leitura contínua de tags RFID
  startTagSimulation() {
    this.tagSimulationInterval = setInterval(() => {
      if (!this.isInventoryRunning) {
        clearInterval(this.tagSimulationInterval);
        return;
      }

      // Simula encontrar uma tag aleatoriamente
      if (Math.random() > 0.3) { // 70% chance de encontrar tag
        const tagData = this.generateRandomTag();
        this.onTagRead(tagData);
      }
    }, 1500 + Math.random() * 2000); // Intervalo variável como real
  }

  // Simula evento de tag lida (equivalente ao eventReadNotify do Android)
  onTagRead(tagData) {
    this.tagCount++;
    
    const tagEntry = `TAG ${this.tagCount.toString().padStart(3, '0')}: ${tagData.epc} | RSSI: ${tagData.rssi} dBm`;
    this.appendToDataOutput(`[${this.getCurrentTime()}] ${tagEntry}`, 'tag');
    
    // Atualiza status
    this.updateRFIDStatus(`Inventory ativo - ${this.tagCount} tags encontradas`);
    
    console.log(`Tag read: ${tagData.epc}, RSSI: ${tagData.rssi}`);
  }

  // Equivalente ao método testFunction() do Android
  testFunction() {
    if (!this.connectedReader || !this.connectedReader.connected) {
      this.showToast("Leitor RFID não conectado", "error");
      return;
    }

    this.testFunctionBtn.disabled = true;
    this.testFunctionBtn.style.background = "#F59E0B";
    this.testFunctionBtn.querySelector('.btn-text').textContent = 'TESTING...';
    
    this.appendToDataOutput(`[${this.getCurrentTime()}] === EXECUTANDO TESTE ===`, 'system');
    
    // Simula as funções de teste do Android (Test1, Test2, Defaults)
    setTimeout(() => {
      const tests = [
        "Antenna power set to 220",
        "Session set to S2", 
        "Default settings applied",
        "Pre-filters configured",
        "Singulation control updated"
      ];
      
      tests.forEach((test, index) => {
        setTimeout(() => {
          this.appendToDataOutput(`[${this.getCurrentTime()}] TEST ${index + 1}: ${test}`, 'test');
        }, index * 500);
      });
      
      setTimeout(() => {
        this.appendToDataOutput(`[${this.getCurrentTime()}] === TESTE CONCLUÍDO ===`, 'system');
        this.testFunctionBtn.disabled = false;
        this.testFunctionBtn.style.background = "#6B46C1";
        this.testFunctionBtn.querySelector('.btn-text').textContent = 'TESTFUNCTION';
        this.showToast("Testes executados com sucesso", "success");
      }, 3000);
      
    }, 1000);
  }

  // Métodos auxiliares
  updateRFIDStatus(status) {
    this.rfidStatus.textContent = status;
  }

  enableButtons() {
    if (this.scanBtn) this.scanBtn.disabled = false;
    this.startInventoryBtn.disabled = false;
    this.testFunctionBtn.disabled = false;
    this.stopInventoryBtn.disabled = true;
  }

  disableButtons() {
    if (this.scanBtn) this.scanBtn.disabled = true;
    this.startInventoryBtn.disabled = true;
    this.testFunctionBtn.disabled = true;
    this.stopInventoryBtn.disabled = true;
  }

  appendToDataOutput(text, type = 'normal') {
    const entry = document.createElement('div');
    entry.className = `tag-entry ${type}`;
    
    if (type === 'tag') {
      entry.innerHTML = `
        <div class="tag-id">${text}</div>
      `;
    } else if (type === 'system') {
      entry.innerHTML = `<div style="color: #6B46C1; font-weight: bold;">${text}</div>`;
    } else if (type === 'test') {
      entry.innerHTML = `<div style="color: #F59E0B; font-weight: bold;">${text}</div>`;
    } else if (type === 'barcode') {
      entry.innerHTML = `<div style="color: #059669; font-weight: bold;">${text}</div>`;
    } else {
      entry.textContent = text;
    }
    
    this.dataOutput.appendChild(entry);
    this.dataOutput.scrollTop = this.dataOutput.scrollHeight;
  }

  generateRandomTag() {
    // Gera um EPC aleatório como no Android
    const epcPrefixes = [
      "E280689400005001",
      "E20034120165403A", 
      "E200341201654040",
      "E200341201654041",
      "E200341201654042"
    ];
    
    const randomPrefix = epcPrefixes[Math.floor(Math.random() * epcPrefixes.length)];
    const randomSuffix = Math.floor(Math.random() * 0xFFFF).toString(16).toUpperCase().padStart(4, '0');
    
    return {
      epc: randomPrefix + randomSuffix,
      rssi: -(Math.floor(Math.random() * 30) + 40), // RSSI entre -40 e -70 dBm
      antenna: Math.floor(Math.random() * 4) + 1,
      timestamp: new Date()
    };
  }

  generateRandomBarcode() {
    // Gera um código de barras aleatório
    const prefixes = ["123456", "789012", "345678", "901234"];
    const randomPrefix = prefixes[Math.floor(Math.random() * prefixes.length)];
    const randomSuffix = Math.floor(Math.random() * 1000000).toString().padStart(6, '0');
    
    return randomPrefix + randomSuffix;
  }

  updateBatteryUI(level) {
    if (!this.batteryStatus) return;
    this.batteryStatus.textContent = `${level}%`;
    this.batteryStatus.style.background = level <= 20 ? '#FEE2E2' : '#E5E7EB';
    this.batteryStatus.style.color = level <= 20 ? '#EF4444' : '#111827';
  }

  getCurrentTime() {
    return new Date().toLocaleTimeString('pt-BR');
  }

  // Equivalente ao Toast.makeText() do Android
  showToast(message, type = 'info') {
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

  // Simula os eventos do ciclo de vida do Android
  onResume() {
    if (this.rfidHandler) {
      this.rfidHandler.onResume();
    }
  }

  onPause() {
    if (this.rfidHandler) {
      this.rfidHandler.onPause();
    }
    
    if (this.isInventoryRunning) {
      this.stopInventory();
    }
    
    if (this.isScanning) {
      this.stopScan();
    }
  }

  onDestroy() {
    if (this.rfidHandler) {
      this.rfidHandler.onDestroy();
    }

    if (this.tagSimulationInterval) {
      clearInterval(this.tagSimulationInterval);
    }
    if (this.batteryInterval) {
      clearInterval(this.batteryInterval);
    }
  }
}

// Inicialização equivalente ao Android onCreate()
document.addEventListener('DOMContentLoaded', () => {
  const app = new HHSampleApp();
  
  // Simula os eventos do ciclo de vida
  window.addEventListener('focus', () => app.onResume());
  window.addEventListener('blur', () => app.onPause());
  window.addEventListener('beforeunload', () => app.onDestroy());
});
