// FinTrack: writes the bank notifications sent by the app into this sheet.
// Run setup() once to get the KEY.

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const THAI_MONTHS = ['ม.ค.', 'ก.พ.', 'มี.ค.', 'เม.ย.', 'พ.ค.', 'มิ.ย.', 'ก.ค.', 'ส.ค.', 'ก.ย.', 'ต.ค.', 'พ.ย.', 'ธ.ค.'];

// Safe to run again, the KEY stays the same.
function setup() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  rawSheet_(ss);
  monthSheet_(ss, new Date());
  const props = PropertiesService.getScriptProperties();
  if (!props.getProperty('KEY')) props.setProperty('KEY', Utilities.getUuid());
  console.log('Your KEY: ' + props.getProperty('KEY'));
}

// Shows which version is deployed when the URL is opened in a browser.
function doGet() {
  return ContentService.createTextOutput('FinTrack script 4 is running');
}

// Body: KEY, info, title, text, one per line.
// Info is tab separated: time, app, then words, type, words, type...
function doPost(e) {
  const [key, info, title, ...rest] = e.postData.contents.split('\n');
  const savedKey = PropertiesService.getScriptProperties().getProperty('KEY');
  if (!savedKey || key !== savedKey) return ContentService.createTextOutput('no');

  // one at a time, so two messages can't take the same row
  const lock = LockService.getScriptLock();
  lock.waitLock(25000);
  try {
    return ContentService.createTextOutput(handle_(info.split('\t'), title, rest.join('\n')));
  } finally {
    lock.releaseLock();
  }
}

function handle_([time, app, ...keywords], title, text) {
  // don't store OTPs, not even in Raw
  if (/OTP|รหัส/i.test(title + '\n' + text)) return 'ignored';

  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const raw = rawSheet_(ss);
  const received = new Date(Number(time));
  const messageTime = messageTime_(ss, text);
  const when = messageTime || received;
  const rule = rule_(keywords, title + '\n' + text);
  const type = rule.type;
  const amount = rule.amount || amount_(text);

  const save = (result, tab = '', row = '') => {
    raw.appendRow([received, when, app, title, text, type, amount || '', result, tab, row].map(plain_));
    return result;
  };
  const all = recentRaw_(raw);
  const recent = all.filter(r => r.app === app && r.title === title && r.text === text);
  // own transfer: same amount out of one app and into another within 5 minutes
  const other = type && all.find(r => r.result === 'logged' && r.app !== app &&
    r.type !== type && r.amount === amount && Math.abs(when - r.when) <= 5 * 60 * 1000);

  // sent before: the reply got lost, or a keyword was just added
  const earlier = recent.find(r => Math.abs(received - r.received) < 1000);
  if (earlier && earlier.result === 'NO KEYWORD' && earlier.tab) {
    if (!type) return 'NO KEYWORD';
    fillIn_(ss, raw, earlier, type, amount);
    if (!other || !markTransfer_(ss, raw, other)) return 'logged';
    // both halves already have a row here
    markTransfer_(ss, raw, { ...earlier, type, amount });
    return 'own transfer';
  }
  if (earlier && !['NO KEYWORD', 'NO AMOUNT'].includes(earlier.result)) return earlier.result;

  // banks sometimes post the same notification twice
  if (recent.some(r => r.tab && (messageTime || Math.abs(received - r.received) < 60 * 1000))) {
    return save('duplicate');
  }
  if (!amount) return save('NO AMOUNT');

  // both halves share the first one's row
  if (other && markTransfer_(ss, raw, other)) {
    return save('own transfer', "'" + other.tab, other.row);
  }

  // the ' stops Sheets from turning "Dec 2026" into a date
  const sheet = monthSheet_(ss, when);
  const row = emptyRow_(sheet);
  sheet.getRange(row, 1, 1, 5).setValues([[day_(ss, when), plain_(item_(app, text)), type, amount, '']]);
  return save(type ? 'logged' : 'NO KEYWORD', "'" + sheet.getName(), row);
}

// The first keyword that matches. {amount} is the number, * is any text.
function rule_(keywords, message) {
  const plain = text => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&').replace(/\s+/g, '\\s+');
  for (let i = 0; i + 1 < keywords.length; i += 2) {
    const pattern = keywords[i].trim().split(/\{amount\}/i)
      .map(part => part.split(/\s*\*[\s*]*/).map(plain).join('[\\s\\S]*?'))
      .join('(\\d[\\d,]*(?:\\.\\d+)?)');
    const m = pattern && message.match(new RegExp(pattern, 'i'));
    if (m) return { type: keywords[i + 1], amount: number_(m[1]) };
  }
  return { type: '', amount: 0 };
}

// First amount in baht, otherwise the first number with two decimals.
function amount_(text) {
  const m = text.match(/(?:฿|THB)\s*(\d[\d,]*(?:\.\d+)?)|(\d[\d,]*(?:\.\d+)?)\s*(?:บาท|baht|THB)/i) ||
    text.match(/(\d[\d,]*\.\d{2})(?!\d)/);
  return m ? number_(m[1] || m[2]) : 0;
}

function number_(text) {
  return text ? Number(text.replace(/,/g, '')) : 0;
}

// The time in the message, or null.
function messageTime_(ss, text) {
  const time = (year, month, day, hour, minute) => Utilities.parseDate(
    `${year}-${month}-${day} ${hour}:${minute}`, ss.getSpreadsheetTimeZone(), 'yyyy-M-d H:m');

  // K PLUS: 23 ธ.ค. 69 09:28 (Buddhist year 2569 = 2026)
  let m = text.match(/(\d{1,2})\s+([ก-๙]+\.[ก-๙]+\.)\s+(\d{2})\s+(\d{1,2}):(\d{2})/);
  if (m && THAI_MONTHS.includes(m[2])) {
    return time(1957 + Number(m[3]), THAI_MONTHS.indexOf(m[2]) + 1, m[1], m[4], m[5]);
  }
  // ttb touch: 23/12/26@09:28
  m = text.match(/(\d{1,2})\/(\d{1,2})\/(\d{2})@(\d{1,2}):(\d{2})/);
  return m ? time(2000 + Number(m[3]), m[2], m[1], m[4], m[5]) : null;
}

// ttb names the receiver, the others only get the app name.
function item_(app, text) {
  const m = text.match(/to account (.+?)\. Available/);
  return m ? m[1] : app;
}

// Finds the month's tab ("Jun 2026" or "June 2026") or makes one.
function monthSheet_(ss, date) {
  const [month, year] = Utilities.formatDate(date, ss.getSpreadsheetTimeZone(), 'M yyyy').split(' ');
  const name = MONTHS[month - 1];
  const pattern = new RegExp(`^${name}[a-z]* ${year}$`, 'i');
  const existing = ss.getSheets().find(s => pattern.test(s.getName().trim()));
  if (existing) return existing;

  const template = ss.getSheetByName('TEMPLATE');
  let sheet;
  if (template) {
    sheet = template.copyTo(ss).setName(`${name} ${year}`);
    // clear the example rows, keep the totals next to them
    sheet.getRange(2, 1, sheet.getMaxRows() - 1, 5).clearContent();
  } else {
    sheet = ss.insertSheet(`${name} ${year}`);
    sheet.getRange(1, 1, 1, 5).setValues([['Date', 'Item', 'In/Out', 'Amount', 'Category']]);
    sheet.getRange(2, 7, 3, 2).setValues([
      ['Total In', '=SUMIF(C:C, "Income", D:D)'],
      ['Total Out', '=SUMIF(C:C, "Expense", D:D)'],
      ['Total', '=H2-H3'],
    ]);
  }
  ss.setActiveSheet(sheet);
  ss.moveActiveSheet(1);
  return sheet;
}

// The date without the time.
function day_(ss, date) {
  const zone = ss.getSpreadsheetTimeZone();
  return Utilities.parseDate(Utilities.formatDate(date, zone, 'yyyy-M-d'), zone, 'yyyy-M-d');
}

// First row where columns A to E are empty.
function emptyRow_(sheet) {
  const max = sheet.getMaxRows();
  const index = sheet.getRange(2, 1, max - 1, 5).getValues()
    .findIndex(row => row.every(cell => cell === ''));
  if (index >= 0) return index + 2;
  sheet.insertRowAfter(max);
  return max + 1;
}

// Fills in a row that had no In/Out, unless it was edited by hand.
function fillIn_(ss, raw, entry, type, amount) {
  const sheet = ss.getSheetByName(entry.tab);
  if (sheet) {
    const range = sheet.getRange(entry.row, 3, 1, 2);
    const [oldType, oldAmount] = range.getValues()[0];
    if (oldType === '' && oldAmount === entry.amount) range.setValues([[type, amount]]);
  }
  raw.getRange(entry.rawRow, 6, 1, 3).setValues([[type, amount, 'logged']]);
}

// Empties In/Out so the totals skip the row. Returns false if the row was moved or edited.
function markTransfer_(ss, raw, entry) {
  const sheet = ss.getSheetByName(entry.tab);
  if (!sheet) return false;
  const range = sheet.getRange(entry.row, 2, 1, 3);
  const [, type, amount] = range.getValues()[0];
  if (type !== entry.type || amount !== entry.amount) return false;
  range.setValues([['Own transfer', '', amount]]);
  raw.getRange(entry.rawRow, 8).setValue('own transfer');
  return true;
}

// Raw keeps every message and its result.
function rawSheet_(ss) {
  const existing = ss.getSheetByName('Raw');
  if (existing) return existing;
  const raw = ss.insertSheet('Raw', ss.getSheets().length);
  raw.appendRow(['Received', 'When', 'App', 'Title', 'Text', 'In/Out', 'Amount', 'Result', 'Tab', 'Row']);
  return raw;
}

// Last 200 messages, newest first.
function recentRaw_(raw) {
  const last = raw.getLastRow();
  const first = Math.max(2, last - 199);
  if (last < first) return [];
  return raw.getRange(first, 1, last - first + 1, 10).getValues()
    .map(([received, when, app, title, text, type, amount, result, tab, row], i) =>
      ({ received, when, app, title, text, type, amount, result, tab, row, rawRow: first + i }))
    .reverse();
}

// Stops Sheets from running text as a formula.
function plain_(value) {
  return typeof value === 'string' && /^[=+\-@]/.test(value) ? "'" + value : value;
}
