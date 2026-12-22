// Optional browser regression for the offline form. No participant data is loaded.
const { chromium } = require("playwright"),
  assert = require("node:assert/strict"),
  fs = require("node:fs"),
  path = require("node:path");
(async () => {
  const browser = await chromium.launch({
    headless: true,
    executablePath: process.env.CHROMIUM_EXECUTABLE,
  });
  try {
    const page = await browser.newPage({
      viewport: { width: 1200, height: 1050 },
    });
    const errors = [];
    page.on("pageerror", (e) => errors.push(e.message));
    page.on("request", (r) => {
      if (!r.url().startsWith("file:")) errors.push(r.url());
    });
    await page.goto(
      require("node:url").pathToFileURL(
        path.resolve(
          __dirname,
          "../../specs/121-dubai-ai-v2/evidence/v22/t051-nghiem-thu.html",
        ),
      ).href,
    );
    const el = (s) => page.locator(s), one = (i) => el(".person").nth(i);
    assert.equal(await el(".person").count(), 5);
    assert.match(await el("#summary").textContent(), /0\/5/);
    for (const width of [360, 600, 900, 1024, 1200]) {
      await page.setViewportSize({ width, height: 1050 });
      assert(
        await page.evaluate(() =>
          document.documentElement.scrollWidth <= innerWidth
        ),
        "overflow at " + width,
      );
    }
    if (process.argv[2]) {
      const pdf = await page.pdf({
        format: "A4",
        preferCSSPageSize: true,
        tagged: true,
      });
      fs.writeFileSync(process.argv[2], pdf, { flag: "wx" });
    }
    await one(0).locator(".start").click();
    assert(await one(1).locator(".start").isDisabled());
    await one(0).locator(".stamp").nth(0).click();
    assert(await one(0).locator(".stamp").nth(0).isDisabled());
    await el("#stop").click();
    for (let i = 0; i < 5; i++) {
      const w = one(i);
      const state = w.locator("select");
      await state.selectOption("alone");
      for (let j = 0; j < 3; j++) {
        await w.locator("input[id]").nth(j).fill(
          String([200, i === 4 ? 301 : 300, 123][j]),
        );
      }
      if (i === 3) assert.match(await el("#summary").textContent(), /Chờ đủ/);
    }
    const summary = () => el("#summary").textContent();
    assert.match(await summary(), /4\/5.*Đạt SC-007/);
    await one(0).locator("select").selectOption("help");
    assert.match(await summary(), /3\/5.*Chưa đạt/);
    await el("#P1-0").fill("-1");
    assert.match(await summary(), /Chờ đủ/);
    await el("#P1-0").fill("");
    await one(0).locator("select").selectOption("unfinished-help");
    await one(0).locator(".ended input").fill("120");
    assert.match(await summary(), /Chờ đủ/);
    await one(0).locator(".ended input").fill("300");
    assert.match(await summary(), /3\/5.*Chưa đạt/);
    await el("#build").fill("=1+1");
    await el("#target").fill('Vị trí, "kiểm thử"');
    const download = page.waitForEvent("download");
    await el("#csv").click();
    const out = fs.readFileSync(await (await download).path(), "utf8");
    assert(out.includes("'=1+1") && out.includes('""kiểm thử""'));
    assert.equal(out.split("\r\n").length, 6);
    assert.deepEqual(errors, []);
    await page.emulateMedia({ media: "print" });
    assert.equal(await el("#paper tbody tr").count(), 5);
    assert.match(
      await el("#paper tbody tr").first().textContent(),
      /Có.*300.*Chưa đạt/,
    );
    assert.match(
      await el("#paper tbody tr").last().textContent(),
      /Không.*301.*Chưa đạt/,
    );
    assert.deepEqual(errors, []);
    console.log(
      "OK offline, 5 widths, timer, 300/301 seconds, assistance, invalid, stopped, CSV and PDF",
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
