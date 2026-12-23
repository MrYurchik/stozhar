# Emergency Guide Content and Dual Verification (APP-404)

Seven safety-critical guides were added to `content/guides/` on 2026-12-23 and
all carry `status: source_verified`. Every guide is a verbatim copy of a
current document of the Ministry of Health of Ukraine (MoH) or the State
Emergency Service of Ukraine (DSNS); see PLAN.md section 7 and AGENTS.md
section 6 for the content rules.

This report records what was captured, how it was captured, and the evidence of
the two independent verification passes required before `source_verified`.

## 1. Sources and metadata

| Guide id | Publisher | Source document | `source_url` | Published | Revised (`source_date`) | `source_sha256` (first 16) | Chars |
|---|---|---|---|---|---|---|---|
| `first-aid-basic` | MoH | МОЗ нагадує: базові правила домедичної допомоги | <https://moz.gov.ua/uk/moz-nagadue-bazovi-pravila-domedichnoi-dopomogi> | 2022-10-10 | 2022-10-10 | `daf124828a5062ae` | 2358 |
| `shelling-safety` | DSNS | Дії під час обстрілів та бомбардувань: правила безпеки | <https://bezpeka.dsns.gov.ua/materials/diyi-pid-chas-obstriliv-ta-bombarduvan-pravyla-bezpeky> | 2026-01-13 | 2026-07-27 | `1fc55a9435c810b4` | 7208 |
| `blackout-safety` | DSNS | Як безпечно приготувати або розігріти їжу, коли немає світла | <https://bezpeka.dsns.gov.ua/materials/yak-bezpechno-pryhotuvaty-abo-rozihrity-yizhu-koly-nemaie-svitla> | 2026-01-13 | 2026-10-23 | `509b7104f22fd4e3` | 9680 |
| `cbrn-radiation-chemical` | DSNS | Радіаційна та хімічна безпека: шляхи та правила евакуації | <https://bezpeka.dsns.gov.ua/materials/radiatsiyna-ta-khimichna-bezpeka-shlyakhy-ta-pravyla-evakuatsiyi> | 2026-01-13 | 2026-07-02 | `b69f7ef021504eaa` | 15970 |
| `mine-safety` | DSNS | Мінна безпека для дітей і дорослих | <https://bezpeka.dsns.gov.ua/materials/minna-bezpeka-dlya-ditey-i-doroslykh> | 2026-01-04 | 2026-10-19 | `7ad05f387f33e99e` | 6567 |
| `water-disinfection` | MoH | Знезараження води та профілактика захворювань, що передаються через воду | <https://moz.gov.ua/uk/znezarazhennja-vodi-ta-profilaktika-zahvorjuvan-scho-peredajutsja-cherez-vodu> | 2023-01-09 | 2023-01-09 | `0bd5323141e7055e` | 4044 |
| `warmth-hypothermia` | DSNS | Гіпотермія: симптоми та перша допомога при переохолодженні | <https://bezpeka.dsns.gov.ua/materials/hipotermiya-symptomy-ta-persha-dopomoha-pry-pereokholodzhenni> | 2026-01-13 | 2026-10-19 | `e55c5eddecb56a25` | 7484 |

- All seven guides have `retrieved_at: 2026-12-23` and `critical: true`
  (`guides-policy.md` lists all seven topics as critical, so the app opens the
  guide card in two taps or fewer).
- `source_date` is the publication date for the two MoH articles (the page
  shows `DD/MM/YYYY`) and the revision date (`dateModified`) for the DSNS
  materials whose JSON-LD metadata carries both `datePublished` and
  `dateModified`; both are recorded above.
- Domains: `medicine` (`first-aid-basic`, `warmth-hypothermia`), `safety`
  (`shelling-safety`, `cbrn-radiation-chemical`, `mine-safety`), `survival`
  (`blackout-safety`, `water-disinfection`).
- The full 64-character checksums are in each guide's frontmatter and equal
  `sha256sum content/guides/originals/<id>.txt`.

## 2. How the text was captured

1. Each source page was fetched over HTTPS on 2026-12-23 with a desktop browser
   `User-Agent` (the apex `dsns.gov.ua` host answers automated clients with a
   Cloudflare challenge; the public safety portal `bezpeka.dsns.gov.ua` and
   `moz.gov.ua` serve the documents directly).
2. Only the article body was extracted: `div.article_content--post` for MoH,
   `section.post-content-box` for DSNS. Site chrome, navigation, the
   share button and the "related materials" carousel were excluded.
3. Block structure was kept (headings, paragraphs, list items, ordered list
   numbers) and written to `originals/<id>.txt` as plain UTF-8 text, one block
   per line, with no rewriting. Inline hyperlinks were reduced to their link
   text, which is what the page text contains; link destinations are not part
   of the stored original (the verifier warns on any Markdown link for this
   reason, and the guides contain no Markdown links).
4. `guides/<id>.md` repeats that text word for word and adds only Markdown
   block markers: `##`/`###` for the source headings, `-` for the source
   bullets and `1.`, `2.`, ... where the source used an ordered list.
5. No PDF was used as a source. The DSNS regional PDF memos are behind the
   same Cloudflare challenge, and the official Ukrainian TCCC materials
   available online are slide decks or a bilingual PDF whose text layer depends
   on the layout. PLAN.md section 7 requires an owner decision when PDF text
   recognition is ambiguous, so APP-404 ships no PDF-derived guide; the MoH
   order No. 441 of 09.03.2022 pre-medical aid procedures remain the
   authoritative legal text for a future guide.

## 3. What each guide contains

| Guide id | Scope | Critical numbers, doses and warnings verified against the source | Images on the source page |
|---|---|---|---|
| `first-aid-basic` | 8 ordered steps for civilians under martial law: own safety, move the casualty, assess, call 103, stop critical bleeding, airway, CPR, recovery position | breathing check 2-3 exhales in 10 s; compression depth 5-6 cm; rate 100-120 per minute; tourniquet as high as possible and record the time; never stop direct pressure before medics arrive | none |
| `shelling-safety` | Types of shelling, rules during an air alarm, actions at home, in public transport and in a private car, on the street, after shelling, prohibitions | stay in shelter until the alarm ends and at least 10 minutes after an artillery shelling; no lift; no balcony or window; do not observe, film or photograph; do not touch weapons or munitions; phones 101 and 103 | 3 photos (illustrations, no instructions) |
| `blackout-safety` | Cooking and food storage without power: gas burners, table gas stoves, open flame, fuel generators, charging stations, batteries | fridge up to 4 h, full freezer up to 2 days; couscous 10 min, buckwheat 20-30 min, bulgur 20-40 min, millet 1 h, barley 2-3 h; soups 1.5-2 h; eggs in a thermos 20-25 min; generator at least 6 m from doors and windows; fuel at least 6 m away; generator breaks 30 min every 5 h; prohibited actions for charging stations and batteries; phone 101 | 3 photos (illustrations, no instructions) |
| `cbrn-radiation-chemical` | Radiation threat and chemical threat: alert signal, sheltering, evacuation routes and two-stage evacuation, actions at home, on the street, in transport and in public places, decontamination after the threat | "Увага всім!" signal 3-5 min; stay sheltered at least 48 h if evacuation is impossible; 2.5 l of bottled water per person per day; rinse eyes 10-15 min; reach home or work within 10 min; 2% ammonia or baking soda solution for masks (2% acetic or citric acid for ammonia, 2-5% baking soda for chlorine); weak 2% soap-soda solution for food; chlorine is heavier than air, ammonia rises; phones 101 and 103 | 3 photos (illustrations, no instructions) |
| `mine-safety` | General mine safety rules, types of explosive hazards, where they occur, how to recognise them, what to do on finding one, how to talk to children about mine safety | prohibited actions list (approach, touch, move, cover, heat, shine a light); step back the same way you came; phones 101, 102, 103 | 5 photos of deminers and warning signs (illustrations, no instructions) |
| `water-disinfection` | Checking water for colour and smell, boiling, chlorine tablets, iodine, potassium permanganate, activated charcoal, prevention rules | boil 10 min, let stand 30 min; iodine 3-4 drops per litre, wait 1 h (extreme cases only, thyroid condition warning); potassium permanganate 1-2 g of solution per litre to pale pink, steep 30 min; activated charcoal 5 tablets per litre, wait at least 8 h; foam or chemical smell means not potable; open-water sources only for technical use | none |
| `warmth-hypothermia` | Hypothermia definition, stages and frostbite degrees, first aid, what is forbidden, prevention, risk to children | body temperature below 35 °C; mild 32-34 °C; moderate 29-32 °C with pulse 50 per minute; severe pulse 36 per minute, breathing 3-4 per minute; warm bath 40-42 °C for 15-30 min; frostbite II at least 2 weeks, III more than a month; prohibited for degrees II-IV: rubbing (especially with snow), opening blisters, rapid warming by fire, coffee and alcohol; children under 3 not below -10 °C, older children not below -20 °C | 2 unique photos (illustrations, no instructions) |

All article images on the DSNS pages are photographs; none of them carries an
instruction that is missing from the text, so every guide is self-contained
offline. `warmth-hypothermia` lists `photo_2025-02-18_14-35-37.jpg` twice
because the source page embeds the same image twice (`small` and `Зображення
1`); the text is unaffected.

## 4. Dual verification record

### Pass 1 — author check (2026-12-23)

- Word-multiset comparison of each extracted original against the stripped
  article container of the downloaded HTML page: every article word is
  present; the only differences are HTML attributes, the MoH date and view
  counter and inline markup splits (for example `ва<strong>с вдома</strong>`
  becomes `вас вдома`, as rendered).
- `python3 content/guides/tools/verify_guides.py --mode ci` → exit 0,
  `7 guide(s), 7 source_verified, 0 unverified`.
- `--mode debug --emit`, `--mode alpha --emit` and `--mode release --emit`
  all pass and emit all seven guides.
- `python3 -m unittest discover -s content/guides/tools/tests -t content/guides/tools`
  → 55 tests OK.

### Pass 2 — independent second-agent check (2026-12-23)

A separate agent with no part in authoring fetched every source URL again and
verified the guides against the live pages:

- Verbatim: normalised text of each live article equals the stored original,
  and the guide body equals the stored original, for all seven guides; no
  added, removed, reordered or reworded words.
- Step order: `first-aid-basic` 8 steps, `water-disinfection` 3 checks,
  `blackout-safety` 4 storage tips, `mine-safety` 3 actions, `warmth-hypothermia`
  4 first-aid steps; `shelling-safety` 1/2 (public transport, own car) and
  `cbrn-radiation-chemical` 1-4 are literal source text.
- Numbers, units, doses, contraindications and phone numbers: all values in
  section 3 were confirmed against the live sources; the only emergency
  numbers cited are 101, 102 and 103, as in the sources.
- Images: every embedded image was opened and reviewed; all are photographs or
  warning-sign photos without instructional text, and no instruction exists
  only in an image.
- Integrity: `sha256sum` of every stored original equals `source_sha256`,
  `source_url` equals the fetched URL, `title` equals the source `<h1>`,
  `source_date` matches the source metadata, and the verifier plus its 55 unit
  tests pass.
- Result: PASS for all seven guides, no content defects.

### Findings recorded by the second pass (non-blocking)

1. The source pages contain "read more here" pointers ("читайте тут", "за
   посиланням"). The guide text keeps the words verbatim but has no link
   targets, because link destinations are not part of the stored original and
   would be dead links offline. Adding in-app cross references is an APP-405
   product decision.
2. Source typos are preserved verbatim, as required: `кровоспинний
   джуг/турнікет` and `медиків.Не залишайте` in `first-aid-basic`, `залити
   кропом` in `blackout-safety`. They must not be corrected in the guide.
3. The MoH `water-disinfection` source states "для знезараження 1 літру
   потрібно 1-2 грами розчину марганцівки", which is ambiguous and
   potentially unsafe as written (1-2 g of potassium permanganate per litre is
   far above the usual dose). The guide copies it exactly. This is a
   source-content risk for the owner to review; changing it would require a
   different source document or an owner-approved replacement, not an edit of
   the text.

## 5. Re-verifying

```bash
# CI gate (also run by scripts/check.sh and GitHub Actions)
python3 content/guides/tools/verify_guides.py --mode ci

# Verifier unit tests
python3 -m unittest discover -s content/guides/tools/tests -t content/guides/tools

# Full repository check
./scripts/check.sh

# Checksums of the stored originals
sha256sum content/guides/originals/*.txt
```

See [content/guides/README.md](../content/guides/README.md) for the format
specification and [docs/wiki/guides-policy.md](wiki/guides-policy.md) for the
policy summary.
