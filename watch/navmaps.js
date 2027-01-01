// navmaps - Ollee Watch Forge
// Turn-by-turn navigation. A phone app writes the next manoeuvre to the
// Forge BLE service (C6FB0001-A37D-40AC-89BE-887D25E1F5B3, RX C6FB0002-...)
// as plain text, 20 bytes max:
//
//   N<sym>|<metres>|<minutes>     e.g. NR|250|12
//   X                             navigation ended
//
// sym: L left, R right, S straight, U u-turn, E exit/roundabout, A arrived,
// ? unknown. A field of -1, missing or unreadable, means unknown.
//
// Display
//   main   <sym> <distance>, e.g. ' R  250' or ' R 1200'
//   day    minutes to destination when 0-39 (the first day digit can't
//          render every character, so larger numbers are left off)
//   PM     distance in km rather than metres: only from 10 km up
//   HR     navigating
//   LAP    manoeuvre close
//
// Warnings are timed, not fixed in distance: the face works out the speed
// from how fast the distance falls, so the same warning is 1 km ahead on a
// motorway and 150 m in town. Without a speed yet, 500 m and 100 m.
//   early     ~30 s ahead, two beeps
//   imminent  ~9 s ahead, three seconds of beeping and a flashing backlight,
//             which carries through wind and engine noise on a scooter.
//             Runs while another face is on screen too.
//   arrival   four beeps and a flash
// Any button silences an alert.
//
// Buttons
//   A       minutes to destination for 5 s (symbol 't')
//   A held  digit sweep 0-9 in every position, to check the segments
//   L       clear the display

const subscribe = E_A_SHORT + E_A_LONG + E_L_SHORT + E_BLE_RX + E_CLOCK_MINUTE;

// No decimal point on a segment display, and '.' and ',' render almost
// invisibly, so '-' separates the tenths in '12-5'.
var SEP = '-';

var navOn = false;
var sym = '?';
var dist = -1;
var eta = -1;
var lastRx = 0;
var lastSym = '';
var view = 0;
var viewTimer = -1;
var beepsLeft = 0;
var ledLeft = 0;
var testStep = 0;
var flashAt = 0;     // when the backlight was last switched on

var prevDist = -1;   // metres at the previous update
var prevAt = 0;      // when it arrived
var speed = 0;       // m/s, smoothed; 0 = not known yet
var warned = 0;      // 0 none, 1 early done, 2 imminent done

function init() {
  // Keep receiving while another face is on screen.
  Ollee.subscribe(E_BLE_RX + E_CLOCK_MINUTE);
}

function enter() {
  view = 0;
  if (ledLeft > 0) silence();   // a flash left over from the background
  Ollee.clear();
  draw();
}

function exit() {
  // Leaving the screen cancels the timers, so their callbacks never run:
  // reset here what they would have reset.
  viewTimer = -1;
  beepsLeft = 0;
  ledLeft = 0;
  Ollee.led_off();
  view = 0;
}

function pad(v, n) {
  var s = String(v);
  while (s.length < n) s = ' ' + s;
  return s;
}

function earlyAt() {
  if (speed <= 0) return 500;
  var d = speed * 30;
  return d < 200 ? 200 : (d > 1500 ? 1500 : d);
}

function lateAt() {
  if (speed <= 0) return 100;
  var d = speed * 9;
  return d < 70 ? 70 : (d > 400 ? 400 : d);
}

// Metres to 9999, then km with PM lit: '12-5' while a tenth fits.
function distText() {
  if (dist < 0) return '----';
  if (dist < 10000) return pad(dist, 4);
  var tenths = Math.round(dist / 100);
  if (tenths < 1000) return String(Math.floor(tenths / 10)) + SEP + String(tenths % 10);
  var km = Math.round(dist / 1000);
  return pad(km > 9999 ? 9999 : km, 4);
}

function draw() {
  if (!Ollee.active()) return;
  Ollee.drawColon(false);
  Ollee.drawHR(navOn);
  if (!navOn) {
    Ollee.drawMain('  ----');
    Ollee.drawDay('');
    Ollee.drawLap(false);
    Ollee.drawPM(false);
    return;
  }
  if (view === 1) {
    Ollee.drawMain(' t' + (eta < 0 ? '----' : pad(eta > 9999 ? 9999 : eta, 4)));
  } else {
    Ollee.drawMain(' ' + sym + distText());
  }
  Ollee.drawDay(eta >= 0 && eta <= 39 ? String(eta) : '');
  Ollee.drawLap(dist >= 0 && dist <= lateAt());
  Ollee.drawPM(view === 0 && dist >= 10000);
}

// Sound and light -----------------------------------------------------------

// These run whether or not the face is on screen, so the imminent warning
// reaches you on the clock face too. Whether a timer created from a
// background handler fires is undocumented, hence the safety net below.
function ring(times) {
  beepsLeft = times;
  ringTick();
}

function ringTick() {
  if (beepsLeft <= 0) return;
  beepsLeft--;
  Ollee.beep();
  if (beepsLeft > 0) Ollee.setTimeout(ringTick, 250);
}

function flash(times) {
  ledLeft = times * 2;
  flashAt = new Date().getTime();
  ledTick();
}

function ledTick() {
  if (ledLeft <= 0) {
    Ollee.led_off();
    return;
  }
  ledLeft--;
  if (ledLeft % 2 === 1) Ollee.led_on();
  else Ollee.led_off();
  Ollee.setTimeout(ledTick, 200);
}

function silence() {
  beepsLeft = 0;
  ledLeft = 0;
  flashAt = 0;
  Ollee.led_off();
}

// If a flash is still counted as running well after it should have ended,
// its timer never fired. Switch the light off by hand.
function sweepStuckFlash(now) {
  if (ledLeft > 0 && flashAt > 0 && now - flashAt > 5000) silence();
}

// Incoming ------------------------------------------------------------------

function ble_rx(data) {
  var s = String(data);
  var head = s.charAt(0);

  if (head === 'X') {
    stopNav();
    draw();
    return;
  }
  if (head !== 'N') return;

  var parts = s.substring(1).split('|');
  var ns = parts[0] ? parts[0].charAt(0) : '?';
  var nd = parts.length > 1 ? parseInt(parts[1], 10) : dist;
  var ne = parts.length > 2 ? parseInt(parts[2], 10) : eta;
  if (isNaN(nd)) nd = dist;
  if (isNaN(ne)) ne = eta;

  var fresh = (ns !== lastSym) || (nd > dist + 50);
  var now = new Date().getTime();
  sweepStuckFlash(now);

  // Speed from how much the distance fell. Jumps and long gaps are ignored;
  // smoothed, so one odd reading can't move the warnings.
  if (!fresh && nd >= 0 && prevDist > nd) {
    var secs = (now - prevAt) / 1000;
    if (secs >= 1 && secs <= 60) {
      var v = (prevDist - nd) / secs;
      if (v >= 0.5 && v <= 60) speed = speed > 0 ? speed * 0.6 + v * 0.4 : v;
    }
  }
  if (nd >= 0) {
    prevDist = nd;
    prevAt = now;
  }

  navOn = true;
  sym = ns;
  dist = nd;
  eta = ne;
  lastRx = now;

  if (fresh) {
    lastSym = ns;
    warned = 0;
    prevDist = nd;
  }

  if (ns === 'A') {
    if (fresh) {
      ring(4);
      flash(4);
    }
  } else if (nd >= 0 && warned < 2 && nd <= lateAt()) {
    warned = 2;
    ring(12);   // 12 beeps 250 ms apart: three seconds
    flash(7);
  } else if (nd >= 0 && warned < 1 && nd <= earlyAt()) {
    warned = 1;
    ring(2);
  } else if (fresh) {
    ring(1);
  }

  draw();
}

// Buttons -------------------------------------------------------------------

function a_short() {
  if (beepsLeft > 0 || ledLeft > 0) {
    silence();
    return;
  }
  view = view === 1 ? 0 : 1;
  if (viewTimer >= 0) {
    Ollee.clearTimeout(viewTimer);
    viewTimer = -1;
  }
  if (view === 1) {
    viewTimer = Ollee.setTimeout(function () {
      view = 0;
      viewTimer = -1;
      draw();
    }, 5000);
  }
  draw();
}

function a_long() {
  silence();
  if (viewTimer >= 0) {
    Ollee.clearTimeout(viewTimer);
    viewTimer = -1;
  }
  view = 0;
  testStep = 0;
  testFrame();
}

function testFrame() {
  if (testStep > 9) {
    viewTimer = -1;
    draw();
    return;
  }
  var d = String(testStep);
  Ollee.drawMain(d + d + d + d + d + d);
  Ollee.drawDay(d);
  Ollee.drawPM(false);
  Ollee.drawLap(false);
  testStep++;
  viewTimer = Ollee.setTimeout(testFrame, 1500);
}

function l_short() {
  if (beepsLeft > 0 || ledLeft > 0) {
    silence();
    return;
  }
  stopNav();
  draw();
}

function stopNav() {
  silence();
  navOn = false;
  sym = '?';
  dist = -1;
  eta = -1;
  lastSym = '';
  warned = 0;
  speed = 0;
  prevDist = -1;
  view = 0;
}

function clock_minute() {
  var now = new Date().getTime();
  sweepStuckFlash(now);
  // Nothing for three minutes: the route is over or the link died.
  if (navOn && now - lastRx > 180000) {
    stopNav();
    draw();
  }
}
