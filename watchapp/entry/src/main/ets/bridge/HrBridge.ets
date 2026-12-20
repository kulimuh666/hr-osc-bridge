import sensor from '@ohos.sensor';
import socket from '@ohos.net.socket';
import preferences from '@ohos.data.preferences';
import batteryInfo from '@ohos.batteryInfo';
import { BusinessError } from '@ohos.base';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { Osc } from '../osc/Osc';

const DOMAIN = 0x0000;
const TAG = 'HrBridge';

/**
 * Reads heart rate + steps from watch sensors and streams them as
 * OSC messages (UDP) to the configured ip:port.
 * Config values follow HRtoVRChat_OSC: ip, port, MaxHR, MinHR.
 * Parameter set follows the HRtoVRChat_OSC avatar parameters.
 */
export class HrBridge {
  private static inst: HrBridge | null = null;

  static get(ctx: Context): HrBridge {
    if (HrBridge.inst === null) {
      HrBridge.inst = new HrBridge(ctx);
    }
    return HrBridge.inst;
  }

  // --- live state (read by UI) ---
  hr: number = 0;
  steps: number = 0;
  battery: number = -1;
  charging: boolean = false;
  running: boolean = false;
  lastOsc: string = '-';

  // --- config (defaults like HRtoVRChat_OSC) ---
  ip: string = '192.168.1.109';
  port: number = 9000;
  maxHR: number = 150;
  minHR: number = 0;
  prefix: string = '/avatar/parameters';

  private ctx: Context;
  private udp: socket.UDPSocket | null = null;
  private beatTimer: number = -1;
  private beatToggle: boolean = false;
  private lastBeatMs: number = 0;
  private lastStepsSent: number = -1;
  private lastBatterySent: number = -1;

  private constructor(ctx: Context) {
    this.ctx = ctx;
  }

  async start(): Promise<boolean> {
    try {
      await this.loadConfig();
      this.udp = socket.constructUDPSocketInstance();
      sensor.on(sensor.SensorId.HEART_RATE, this.onHr);
      sensor.on(sensor.SensorId.PEDOMETER, this.onSteps);
      this.readBattery();
      this.beatTimer = setInterval(() => this.tick(), 250);
      this.running = true;
      hilog.info(DOMAIN, TAG, 'started target=%{public}s:%{public}d', this.ip, this.port);
      return true;
    } catch (e) {
      hilog.error(DOMAIN, TAG, 'start failed: %{public}s', JSON.stringify(e));
      return false;
    }
  }

  stop(): void {
    try {
      sensor.off(sensor.SensorId.HEART_RATE, this.onHr);
      sensor.off(sensor.SensorId.PEDOMETER, this.onSteps);
      if (this.beatTimer >= 0) {
        clearInterval(this.beatTimer);
        this.beatTimer = -1;
      }
      if (this.udp !== null) {
        this.udp.close().catch((e: BusinessError) => {
          hilog.warn(DOMAIN, TAG, 'close failed: %{public}s', e.message);
        });
        this.udp = null;
      }
      this.running = false;
      this.hr = 0;
      hilog.info(DOMAIN, TAG, 'stopped');
    } catch (e) {
      hilog.error(DOMAIN, TAG, 'stop failed: %{public}s', JSON.stringify(e));
    }
  }

  private async loadConfig(): Promise<void> {
    const prefs = await preferences.getPreferences(this.ctx, 'config');
    this.ip = (await prefs.get('ip', this.ip)) as string;
    this.port = (await prefs.get('port', this.port)) as number;
    this.maxHR = (await prefs.get('maxhr', this.maxHR)) as number;
    this.minHR = (await prefs.get('minhr', this.minHR)) as number;
    this.prefix = (await prefs.get('prefix', this.prefix)) as string;
  }

  async saveConfig(ip: string, port: number): Promise<void> {
    this.ip = ip;
    this.port = port;
    const prefs = await preferences.getPreferences(this.ctx, 'config');
    await prefs.put('ip', ip);
    await prefs.put('port', port);
    await prefs.flush();
  }

  private tick(): void {
    // isHRBeat: toggle on every estimated beat (60s / bpm)
    if (this.hr > 30) {
      const period: number = Math.floor(60000 / this.hr);
      const now: number = Date.now();
      if (now - this.lastBeatMs >= period) {
        this.lastBeatMs = now;
        this.beatToggle = !this.beatToggle;
        this.send(Osc.bool(this.prefix + '/isHRBeat', this.beatToggle));
      }
    }
    // battery refresh every tick is cheap; send only on change
    this.readBattery();
  }

  private readBattery(): void {
    try {
      const soc: number = batteryInfo.batterySOC;
      const st: number = batteryInfo.chargingStatus;
      if (soc !== this.battery || (st > 0) !== this.charging) {
        this.battery = soc;
        this.charging = st > 0;
        this.send(Osc.int(this.prefix + '/Battery', this.battery));
        this.send(Osc.bool(this.prefix + '/isCharging', this.charging));
      }
    } catch (e) {
      hilog.warn(DOMAIN, TAG, 'battery read failed');
    }
  }

  private onHr = (data: sensor.HeartRateResponse): void => {
    const v: number = data.heartRate;
    if (typeof v !== 'number' || v < 20 || v > 250) {
      return;
    }
    if (v === this.hr) {
      return;
    }
    this.hr = v;
    const range: number = Math.max(this.maxHR - this.minHR, 1);
    const pct: number = Math.min(Math.max((v - this.minHR) / range, 0), 1);
    const full: number = 2 * pct - 1;
    this.send(Osc.int(this.prefix + '/HR', v));
    this.send(Osc.float(this.prefix + '/HRPercent', pct));
    this.send(Osc.float(this.prefix + '/FullHRPercent', full));
    this.send(Osc.bool(this.prefix + '/isHRConnected', true));
    this.send(Osc.bool(this.prefix + '/isHRActive', true));
    hilog.info(DOMAIN, TAG, 'HR=%{public}d', v);
  };

  private onSteps = (data: sensor.PedometerResponse): void => {
    const s: number = data.steps;
    if (typeof s !== 'number' || s < 0) {
      return;
    }
    this.steps = s;
    if (s !== this.lastStepsSent) {
      this.lastStepsSent = s;
      this.send(Osc.int(this.prefix + '/Steps', s));
    }
  };

  private send(bytes: Uint8Array): void {
    if (this.udp === null) {
      return;
    }
    try {
      this.lastOsc = String.fromCharCode(...Array.from(bytes.slice(0, 20)));
      const addr: socket.NetAddress = {
        address: this.ip,
        port: this.port
      };
      const opts: socket.UDPSendOptions = {
        data: bytes.buffer as ArrayBuffer,
        address: addr
      };
      this.udp.send(opts).then(() => {
      }).catch((e: BusinessError) => {
        hilog.warn(DOMAIN, TAG, 'send failed: %{public}s', e.message);
      });
    } catch (e) {
      hilog.warn(DOMAIN, TAG, 'send error: %{public}s', JSON.stringify(e));
    }
  }
}