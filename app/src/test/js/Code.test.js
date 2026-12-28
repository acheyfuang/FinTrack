// Runs Code.gs against a fake sheet: node app/src/test/js/Code.test.js
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const code = fs.readFileSync(path.join(__dirname, '../../main/assets/Code.gs'), 'utf8');

class FakeSheet {
  constructor(ss, name, rows = []) { this.ss = ss; this.name = name; this.rows = rows; }
  getName() { return this.name; }
  setName(name) { this.name = name; return this; }
  getMaxRows() { return 50; }
  getLastRow() { return this.rows.length; }
  // Sheets drops a leading '
  appendRow(row) { this.rows.push(row.map(v => typeof v === 'string' ? v.replace(/^'/, '') : v)); }
  copyTo(ss) {
    const copy = new FakeSheet(ss, 'Copy', this.rows.map(r => [...r]));
    ss.sheets.push(copy);
    return copy;
  }
  getRange(row, col, height = 1, width = 1) {
    const each = fn => {
      for (let r = 0; r < height; r++) for (let c = 0; c < width; c++) fn(r, c);
    };
    const put = (r, c, v) => {
      while (this.rows.length < row + r) this.rows.push([]);
      this.rows[row + r - 1][col + c - 1] = v;
    };
    return {
      getValues: () => Array.from({ length: height }, (_, r) => Array.from({ length: width },
        (_, c) => (this.rows[row + r - 1] || [])[col + c - 1] ?? '')),
      setValues: values => each((r, c) => put(r, c, values[r][c])),
      setValue: value => put(0, 0, value),
      clearContent: () => each((r, c) => { if (this.rows[row + r - 1]) put(r, c, ''); }),
    };
  }
}

function start(withTemplate = true) {
  const ss = {
    sheets: [],
    getSheets() { return this.sheets; },
    getSheetByName(name) { return this.sheets.find(s => s.name === name) || null; },
    insertSheet(name) { const s = new FakeSheet(this, name); this.sheets.push(s); return s; },
    getSpreadsheetTimeZone: () => 'UTC',
    setActiveSheet() {},
    moveActiveSheet() {},
  };
  if (withTemplate) {
    ss.sheets.push(new FakeSheet(ss, 'TEMPLATE', [
      ['Date', 'Item', 'In/Out', 'Amount', 'Category'],
      ['old', 'Example', 'Income', 1, 'Salary', '', 'Total In', '=SUM'],
    ]));
  }
  const context = {
    console: { log() {} },
    SpreadsheetApp: { getActiveSpreadsheet: () => ss },
    PropertiesService: { getScriptProperties: () => ({ getProperty: () => 'KEY', setProperty() {} }) },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    ContentService: { createTextOutput: text => text },
    Utilities: {
      parseDate(text) {
        const [y, m, d, h = 0, min = 0] = text.split(/[- :]/).map(Number);
        return new Date(Date.UTC(y, m - 1, d, h, min));
      },
      formatDate: (date, zone, format) => format === 'M yyyy'
        ? `${date.getUTCMonth() + 1} ${date.getUTCFullYear()}`
        : `${date.getUTCFullYear()}-${date.getUTCMonth() + 1}-${date.getUTCDate()}`,
    },
  };
  vm.runInNewContext(code, context);
  // messages arrive two minutes apart by default
  let clock = Date.UTC(2026, 11, 23, 9);
  const send = (key, app, title, text, time = (clock += 120000)) =>
    context.doPost({ postData: { contents: [key, `${time}\t${app}`, title, text].join('\n') } });
  return { ss, send, rows: name => ss.getSheetByName(name).rows };
}

const K_PLUS = 'K PLUS\tรายการเงินเข้า\tIncome\tรายการโอน/ถอน\tExpense';
const TTB = 'ttb touch\tMoney transfer-Success\tExpense';
const kIn = (amount, time) => ['KEY', K_PLUS, 'รายการเงินเข้า',
  `บัญชี xxx-x-x0000-x จำนวนเงิน ${amount} บาท วันที่ 23 ธ.ค. 69 ${time} น.`];
const ttbOut = (amount, time) => ['KEY', TTB, 'Money transfer-Success',
  `You transferred ${amount} Baht to account KBANK X0000 NAME. Available balance 4,000.00Baht. 23/12/26@${time}`];

// New month tab: keeps the totals, clears the example row.
{
  const { send, rows } = start();
  assert.equal(send(...kIn('1,700.50', '09:28')), 'logged');
  const row = rows('Dec 2026')[1];
  assert.equal(row[0].toISOString(), '2026-12-23T00:00:00.000Z');
  assert.deepEqual([...row.slice(1, 5)], ['K PLUS', 'Income', 1700.5, '']);
  assert.deepEqual([...row.slice(6)], ['Total In', '=SUM']);
  assert.equal(rows('TEMPLATE')[1][1], 'Example');

  // repeated message, then a new one
  assert.equal(send(...kIn('1,700.50', '09:28')), 'duplicate');
  assert.equal(send(...ttbOut('45.00', '10:00')), 'logged');
  assert.deepEqual([...rows('Dec 2026')[2].slice(1, 4)], ['KBANK X0000 NAME', 'Expense', 45]);
}

// Own transfer: one row, In/Out empty.
{
  const { send, rows } = start();
  assert.equal(send(...ttbOut('700.00', '09:27')), 'logged');
  assert.equal(send(...kIn('700.00', '09:28')), 'own transfer');
  assert.deepEqual([...rows('Dec 2026')[1].slice(1)], ['Own transfer', '', 700, '', '', 'Total In', '=SUM']);

  // repeats of either half add nothing
  assert.equal(send(...ttbOut('700.00', '09:27')), 'duplicate');
  assert.equal(send(...kIn('700.00', '09:28')), 'duplicate');
  assert.equal(rows('Dec 2026').length, 2);
}

// Too far apart, or the row was edited: both stay.
{
  const { send, rows } = start();
  send(...ttbOut('700.00', '09:00'));
  assert.equal(send(...kIn('700.00', '09:28')), 'logged');
}
{
  const { send, rows } = start();
  send(...ttbOut('700.00', '09:27'));
  rows('Dec 2026')[1][3] = 650;
  assert.equal(send(...kIn('700.00', '09:28')), 'logged');
  assert.equal(rows('Dec 2026')[1][3], 650);
}

// Existing tab with a long month name.
{
  const { ss, send } = start();
  ss.insertSheet('December 2026');
  send(...kIn('1.00', '09:28'));
  assert.equal(ss.getSheetByName('Dec 2026'), null);
}

// Wrong key, OTP, no amount, no keyword, no TEMPLATE tab.
{
  const { ss, send } = start(false);
  assert.equal(send('WRONG', 'K PLUS', 'a', 'b'), 'no');
  assert.equal(send('KEY', 'K PLUS', 'x', 'Your OTP is 000000'), 'ignored');
  assert.equal(ss.sheets.length, 0);
  assert.equal(send('KEY', 'K PLUS', 'Hello', 'No money here'), 'NO AMOUNT');
  assert.equal(send('KEY', 'TrueMoney', 'Promo', 'Get 50 บาท back'), 'NO KEYWORD');
  assert.equal(send(...kIn('1.00', '09:28')), 'logged'); // works without a TEMPLATE tab
}

// No keyword: recorded with In/Out empty, filled in once a keyword is added.
{
  const { send, rows } = start();
  const text = 'Balance $900.00. You paid $1,012.50 at SHOP';
  const time = Date.UTC(2026, 11, 23, 9);
  assert.equal(send('KEY', 'AU Bank', 'Card', text, time), 'NO KEYWORD');
  const row = rows('Dec 2026')[1];
  assert.deepEqual([...row.slice(1, 5)], ['AU Bank', '', 900, '']);
  row[4] = 'Food';

  // keyword that doesn't match
  assert.equal(send('KEY', 'AU Bank\twrong\tExpense', 'Card', text, time), 'NO KEYWORD');
  const app = 'AU Bank\tCard * paid ${amount} at\tExpense';
  assert.equal(send('KEY', app, 'Card', text, time), 'logged');
  assert.equal(send('KEY', app, 'Card', text, time), 'logged'); // resent after a lost reply
  assert.deepEqual([...row.slice(1, 5)], ['AU Bank', 'Expense', 1012.5, 'Food']);
  assert.equal(rows('Dec 2026').length, 2);

  // same text another day is a new transaction
  assert.equal(send('KEY', app, 'Card', text, time + 86400000), 'logged');
  assert.equal(rows('Dec 2026').length, 3);
  assert.equal(send('KEY', app, 'Card', text, time + 86400000 + 5000), 'duplicate');
}

// A row filled in by hand is left alone.
{
  const { send, rows } = start();
  const time = Date.UTC(2026, 11, 23, 9);
  send('KEY', 'Bank', 'Hi', 'Got 50 THB', time);
  rows('Dec 2026')[1][2] = 'Expense';
  assert.equal(send('KEY', 'Bank\tGot {amount}\tIncome', 'Hi', 'Got 50 THB', time), 'logged');
  assert.equal(rows('Dec 2026')[1][2], 'Expense');
}

// Another language, and * matching nothing.
{
  const { send, rows } = start();
  const app = 'JP Bank\t出金 {amount}円\tExpense\tお知らせ * 入金 {amount}円\tIncome';
  assert.equal(send('KEY', app, 'お知らせ', '入金 3,000円'), 'logged');
  assert.deepEqual([...rows('Dec 2026')[1].slice(1, 4)], ['JP Bank', 'Income', 3000]);
}

// Real message formats with fake numbers. K PLUS uses double spaces.
{
  const { send, rows } = start();
  const ttb = 'ttb touch\tMoney transfer-Success\tExpense\tMoney transfer-Success * transferred {amount} Baht\tExpense';
  const kplus = 'K PLUS\tรายการเงินเข้า\tIncome\tรายการโอน/ถอน\tExpense\tรายการเงินเข้า * จำนวนเงิน {amount} บาท\tIncome';
  assert.equal(send('KEY', ttb, 'Money transfer-Success',
    'You transferred 1.00 Baht to account KBANK X0000 นาย ทดสอบ. Available balance 4,000.00Baht. 26/12/26@16:23'), 'logged');
  assert.deepEqual([...rows('Dec 2026')[1].slice(1, 4)], ['KBANK X0000 นาย ทดสอบ', 'Expense', 1]);
  assert.equal(send('KEY', kplus, 'รายการเงินเข้า',
    'บัญชี xxx-x-x0000-x  จำนวนเงิน 1.00 บาท  วันที่ 26 ธ.ค. 69  16:23 น.'), 'own transfer');
  assert.equal(rows('Raw')[2][1].toISOString(), '2026-12-26T16:23:00.000Z');
  assert.deepEqual([...rows('Dec 2026')[1].slice(1, 4)], ['Own transfer', '', 1]);

  // money from someone else
  assert.equal(send('KEY', kplus, 'รายการเงินเข้า',
    'บัญชี xxx-x-x0000-x  จำนวนเงิน 250.00 บาท  วันที่ 26 ธ.ค. 69  17:00 น.'), 'logged');
  assert.deepEqual([...rows('Dec 2026')[2].slice(1, 4)], ['K PLUS', 'Income', 250]);
}

// Keywords the app makes from the real messages.
{
  const { send, rows } = start();
  const time = Date.UTC(2026, 11, 26, 9);
  const ttb = ['Money transfer-Success', 'You transferred 1.00 Baht to account KBANK X0000 นาย ทดสอบ. ' +
    'Available balance 4,000.00Baht. 26/12/26@16:23', time];
  const kplus = ['รายการเงินเข้า', 'บัญชี xxx-x-x0000-x  จำนวนเงิน 250.00 บาท  วันที่ 26 ธ.ค. 69  16:40 น.', time + 5000];
  assert.equal(send('KEY', 'ttb touch', ...ttb), 'NO KEYWORD');
  assert.equal(send('KEY', 'K PLUS', ...kplus), 'NO KEYWORD');
  assert.equal(send('KEY', 'ttb touch\tMoney transfer-Success * transferred {amount} Baht\tExpense', ...ttb), 'logged');
  assert.equal(send('KEY', 'K PLUS\tรายการเงินเข้า * จำนวนเงิน {amount} บาท\tIncome', ...kplus), 'logged');
  assert.deepEqual(rows('Dec 2026').slice(1).map(r => [...r.slice(1, 4)]),
    [['KBANK X0000 นาย ทดสอบ', 'Expense', 1], ['K PLUS', 'Income', 250]]);
}

// Messages rejected by an old script can be sent again, in any order.
{
  const { ss, send, rows } = start();
  const time = Date.UTC(2026, 11, 26, 9);
  const ttb = (minute, t) => ['KEY', TTB, 'Money transfer-Success',
    `You transferred 1.00 Baht to account KBANK X0000 NAME. Available balance 4,000.00Baht. 26/12/26@16:${minute}`, t];
  const kplus = (minute, t) => ['KEY', K_PLUS, 'รายการเงินเข้า',
    `บัญชี xxx-x-x0000-x  จำนวนเงิน 1.00 บาท  วันที่ 26 ธ.ค. 69  16:${minute} น.`, t];
  const messages = [kplus(23, time + 125000), kplus(21, time + 5000), ttb(21, time), ttb(23, time + 120000)];
  ss.insertSheet('Raw').appendRow(['Received']);
  for (const [, info, title, text, t] of messages) {
    rows('Raw').push([new Date(t), new Date(t), `${t}\t${info}`, title, text, '', 1, 'duplicate', '', '']);
  }
  messages.forEach(m => send(...m));
  assert.deepEqual(rows('Dec 2026').slice(1).map(r => [...r.slice(1, 4)]),
    [['Own transfer', '', 1], ['Own transfer', '', 1]]);
}

// Own transfer where one half gets its keyword later.
{
  const { send, rows } = start();
  const time = Date.UTC(2026, 11, 23, 9, 27);
  const other = ['Top up', 'Received 700.00 Baht', time];
  assert.equal(send('KEY', 'Wallet', ...other), 'NO KEYWORD');
  assert.equal(send(...ttbOut('700.00', '09:28')), 'logged');
  assert.equal(send('KEY', 'Wallet\tReceived {amount} Baht\tIncome', ...other), 'own transfer');
  assert.deepEqual(rows('Dec 2026').slice(1).map(r => [...r.slice(1, 4)]),
    [['Own transfer', '', 700], ['Own transfer', '', 700]]);
}

console.log('Code.gs: all checks passed');
