import { HrBridge } from '../bridge/HrBridge';

@Entry
@Component
struct Index {
  @State hrText: string = '--';
  @State stepsText: string = '--';
  @State batteryText: string = '--';
  @State running: boolean = false;
  @State ipText: string = '192.168.1.109';
  @State portText: string = '9000';
  private bridge: HrBridge = HrBridge.get(getContext(this));
  private refreshTimer: number = -1;

  aboutToAppear(): void {
    this.refreshTimer = setInterval(() => this.refresh(), 1000);
  }

  aboutToDisappear(): void {
    if (this.refreshTimer >= 0) {
      clearInterval(this.refreshTimer);
    }
  }

  private refresh(): void {
    this.hrText = this.bridge.hr > 0 ? `${this.bridge.hr} bpm` : '--';
    this.stepsText = `${this.bridge.steps}`;
    this.batteryText = this.bridge.battery >= 0
      ? `${this.bridge.battery}%${this.bridge.charging ? ' ⚡' : ''}`
      : '--';
    this.running = this.bridge.running;
  }

  private toggle(): void {
    if (this.running) {
      this.bridge.stop();
      this.running = false;
    } else {
      const port: number = parseInt(this.portText, 10);
      this.bridge.saveConfig(this.ipText, isNaN(port) ? 9000 : port).then(() => {
        this.bridge.start().then((ok: boolean) => {
          this.running = ok;
          if (!ok) {
            console.error('HrOsc', 'start failed');
          }
        });
      });
    }
  }

  build() {
    Scroll() {
      Column({ space: 8 }) {
        Text('HR OSC Bridge')
          .fontSize(20)
          .fontWeight(FontWeight.Bold)
          .fontColor('#4FC3F7')

        Text(this.hrText)
          .fontSize(34)
          .fontWeight(FontWeight.Bold)
          .margin({ top: 8, bottom: 4 })

        Row() {
          Text(`Steps: ${this.stepsText}`)
            .fontSize(14)
            .layoutWeight(1)
          Text(`Akku: ${this.batteryText}`)
            .fontSize(14)
        }
        .width('90%')

        Text(`→ ${this.bridge.ip}:${this.bridge.port}`)
          .fontSize(12)
          .fontColor('#888888')

        TextInput({ text: this.ipText, placeholder: 'Ziel-IP' })
          .fontSize(14)
          .width('90%')
          .onChange((v: string) => {
            this.ipText = v;
          })

        TextInput({ text: this.portText, placeholder: 'Port (9000)' })
          .fontSize(14)
          .width('90%')
          .type(InputType.Number)
          .onChange((v: string) => {
            this.portText = v;
          })

        Button(this.running ? 'Stop' : 'Start')
          .width('60%')
          .margin({ top: 8 })
          .onClick(() => {
            this.toggle();
          })
      }
      .width('100%')
      .padding(16)
    }
    .width('100%')
    .height('100%')
    .align(Alignment.Top)
  }
}