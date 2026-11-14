# Mail se SR Order — Approach

Order mail se SR order banane wala module kaise socha gaya, kyun aise socha gaya, aur kaunsi file kya karti hai.

> Ye design document hai, manual nahi. API kaise call karni hai wo [MailOrderAPIDOCS.md](../API-DOCS/MailOrderAPIDOCS.md) mein hai, aur server setup [MIGRATIONS.md](../Database-Documention/MIGRATIONS.md) mein.

---

## 1. Problem kya thi

SR order haath se banta tha. Buyer mail bhejta, koi usme se buyer, PO number, delivery date aur saari line dekh kar form bharta. Har buyer ka format alag — kisi ka "Order No", kisi ka "Purchase Order Number", koi Excel ki table mein, koi PDF mein, koi mail ke andar hi likh deta.

**Maqsad:** form apne aap bhar jaye. Aadmi form bhare nahi, **bhara hua form check kare**.

Ye farak bada hai. Automation ka faida faisla lena nahi hai — faisla aaj bhi aadmi hi leta hai. Faida ye hai ki wo typing ke bajaye **verification** kar raha hai.

---

## 2. Poora flow

```
Buyer ne order mail bheja
   │
   ▼
Gmail ne Pub/Sub topic pe publish kiya          ← polling nahi, Gmail khud batata hai
   │
   ▼  push
POST /public/gmail/push      → 200 turant, kaam alag thread pe
   │
   ▼
Subject mein "Reason: ORIGINAL" hai?  ── nahi ──▶ status NOT_AN_ORDER, baat khatam
   │ haan
   ▼
Order kahan likha hai?
   ├── PDF / Excel / Word attachment  → bucket mein save + text nikala
   └── sirf mail body                 → bucket mein kuch nahi, text seedha DB mein
   │
   ▼
AI ne fixed JSON mein padha        ← schema server pe enforce, toota JSON aa hi nahi sakta
   │
   ▼
Naam → master (Java, exact match)  ← "ABC Textile" → Buyer row,  "ABC-101" → SKU row
   │
   ▼
mail_order ki row banti hai — status READY ya NEEDS_REVIEW
   │
   ▼
Admin dekhta hai, galti sudharta hai, approve dabata hai
   │
   ▼
SROrderService.create(...)  →  SR-48 ban gaya
```

**SR order kabhi apne aap nahi banta.** Har mail ek row pe rukti hai jise kisi ko dekhna padta hai, chahe padhayi kitni hi theek lagi ho.

---

## 3. Bade faisle, aur unki wajah

### 3.1 Polling ki jagah push

Pehla design har 5 minute mailbox check karne ka tha. Hata diya.

Gmail `users.watch` se Pub/Sub topic pe notification bhejta hai, Pub/Sub hamare webhook pe push karta hai. Har mail pe **theek ek call**, aur khali check bilkul nahi.

Ek baat samajhna zaroori hai: **notification mein mail nahi aata.** Usme sirf `historyId` hota hai — "tumhare mailbox mein kuch badla, aur yahan tak badla". Phir hum `history.list` se poochte hain ki kya badla. Isiliye `lastHistoryId` **database mein** rehta hai, memory mein nahi — restart pe jagah kho nahi sakti.

Ek hi scheduled job hai, aur wo mailbox nahi dekhta: `watch` 7 din baad expire hota hai (Google ka niyam, iska koi setting nahi), toh har ghante dekha jata hai aur 3 din bache tab renew kar diya jata hai. Iska poora hisaab [section 3.8](#38-chup-mailbox-wali-samasya) mein.

### 3.2 "Ye order hai ya nahi" ka faisla Java leta hai, AI nahi

Subject mein `Reason: ORIGINAL` hona chahiye. Ye business rule hai, raay nahi — toh [SubjectValidator](../src/main/java/D/A/P/ERP/service/mail/SubjectValidator.java) mein saaf Java se tay hota hai, aur fail hone wali mail **extraction tak jati hi nahi**.

Dono wajah barabar ki hain:

- **Kharcha** — jo order hai hi nahi uspe model call karne ka koi matlab nahi. Aisi mail ek DB row mein nipat jati hai.
- **Bharosa** — model se poocho "kya ye order hai?" toh kabhi-kabhi wo duplicate ya revision pe bhi haan keh dega, aur uske aage ka poora system us haan ko sach maan lega.

`\b` bhi jaan-boojh kar hai: `ORIGINALLY` ko `ORIGINAL` nahi maana jata.

### 3.3 JSON fix, aur server se enforce

AI ka jawab [OrderExtractionSchema](../src/main/java/D/A/P/ERP/service/mail/ai/OrderExtractionSchema.java) ke `strict` schema se bandha hai. Jo is shape ka nahi hai wo **wapas aa hi nahi sakta**.

Isse ek poora kism ka failure khatam ho jata hai: na toota JSON, na badla hua field naam, na number ki jagah string. Aur isi wajah se extraction service mein koi retry loop nahi hai aur koi "thoda bardasht karne wala" parser nahi likha gaya.

Schema ka dhancha SR create payload se **field-dar-field milta hai**. Customer chahe jaise likhe, aage sab kuch ek hi shape dekhta hai.

**Har field required bhi hai aur nullable bhi.** Ye jodi hi "order mein likha hi nahi tha" ko ek asli jawab banati hai — model ko har field ka jawab dena padta hai, aur `null` imandaar jawab hai. Field optional chhod dete toh "missing" aur "bataya nahi gaya" bilkul ek jaise dikhte.

### 3.4 Prompt ka ek hi maqsad: jhooth se sach bolna aasan ho

[OrderExtractionPrompt](../src/main/java/D/A/P/ERP/service/mail/ai/OrderExtractionPrompt.java) ke 9 rules ek hi taraf ishara karte hain:

| Rule | Kyun |
|---|---|
| Value banao mat, `null` do | `null` kisi ka ek minute leta hai. Sahi lagta hua anumaan ek galat order banata hai, aur kisi ko check karne ka khayal hi nahi aata |
| Calculate mat karo | Total ko qty se divide karke rate mat nikalo, upar wali line ka qty neeche mat khicho |
| Koi line mat chhodo | Do line ek jaisi hon tab bhi. Total/subtotal/tax ki line **mat jodo** |
| Ambiguous date pe `null` | `03/04/2026` kisi ke liye 3 April hai kisi ke liye 4 March. Document isko settle nahi karta, toh hum bhi nahi karenge |
| Contradiction resolve mat karo | `conflicts` mein likho. Do ulte numbers mein se ek chunna wahi faisla hai jo aadmi ko lena chahiye |
| Signature/quoted reply chhodo | `"On 12 Nov 2026, X wrote:"` ke neeche ka purana mail hai, ye order nahi |
| Naam-code jaise ke taise copy karo | Spelling theek mat karo — yahi text master se match hona hai |
| Har line ka `evidence` do | Document ki wahi line, quote karke |

`evidence` chhota dikhta hai par kaam bada karta hai: *"quantity galat hai"* aur *"quantity galat padhi gayi"* do alag problem hain, aur dono ka ilaaj alag hai.

### 3.5 Master matching mein AI bilkul nahi

Model text deta hai — `"ABC Textile"`, `"ABC-101"`, `"USD"`. Us text ka kaunsi row se matlab hai, ye [OrderMasterMatcher](../src/main/java/D/A/P/ERP/service/mail/OrderMasterMatcher.java) tay karta hai, saadharan Java lookup se.

Model se uid mangwate toh wo aisa uid banata jo **dekhne mein bilkul sahi** lagta aur hota hi nahi.

Har match **exact** hai, sirf case chhodkar. Milta-julta match jaan-boojh kar nahi kiya:

> Galat match is pipeline ka sabse bura failure hai, kyunki wo **dikhta nahi**. Order poora lagta hai, admin ko bhara hua form dikhta hai, aur galti tab pata chalti hai jab galat rug truck pe chadh chuka hota hai. Match na hona iske muqable shor machata hai — line admin ke paas ruk jati hai.

SKU 4 tarike se dhoondha jata hai, mazbooti ke kram mein: buyer ka code → barcode → buyer ka naam → hamara style name. Aakhri do kamzor hain kyunki do SKU ka naam ek ho sakta hai (ek style, teen size) — toh wo tabhi ginte hain jab **theek ek** SKU us naam ka ho. Do mile toh kuch nahi lautata, aur line admin ke paas jati hai; warna sikka uchaal kar tay hota ki kaunsa size banega.

### 3.6 Har field do baar rakha gaya

| Column | Kya hai |
|---|---|
| `buyerNameText` | mail ne jo likha, lafz-ba-lafz. Kabhi nahi badalta |
| `buyer` / `buyerUid` | humne jisse match kiya. Match na ho toh `null` |

Line pe bhi wahi — `itemCodeText`/`itemNameText` buyer ke shabd, `sku` humara jawab.

**Dono rakhne ki wajah:** sirf match rakhte toh screen pe galat match ko pakadne ka koi zariya hi na hota. Dono saath dikhne se admin `ABC Textile → ABC Textiles Pvt Ltd` ek nazar mein pakad leta hai.

Isi wajah se `bodyText`, `extractedJson` aur line ka `evidence` **edit nahi ho sakte**. Wo is baat ka record hain ki aaya kya tha, aur galat padha gaya order hamesha us cheez se mila kar dekha ja sakna chahiye jisse wo padha gaya.

### 3.7 Ek mail = ek transaction

[MailOrderIngestService.ingestMessage](../src/main/java/D/A/P/ERP/service/mail/MailOrderIngestService.java) `REQUIRES_NEW` pe chalta hai.

- Beech mein fail ho toh **kuch bachta nahi** — aadha order nahi, "ho gaya" kehti row nahi. Agli notification shuru se utha leti hai.
- Kaamyab ho toh Gmail id ke saath likh jata hai, aur us column ka unique index doosri koshish mana kar deta hai.
- Bucket mein likhi file transaction rollback hone pe **delete ho jati hai** — warna aisi file reh jati jiski koi row nahi.
- Bees mein se ek mail kharab ho toh baaki unnees uske saath nahi girte.

Pointer (`lastHistoryId`) tabhi aage badhta hai jab batch ki **har mail likhi ja chuki ho** — order ke roop mein, "order nahi hai" ke roop mein, ya FAILED ke roop mein. Jo mail bina kuch chhode phenk gayi uske aage pointer badha dete toh wo hamesha ke liye kho jati.

### 3.8 Chup mailbox wali samasya

Ye is module ka sabse chupa hua khatra hai, aur isliye iske liye alag se kaam kiya gaya hai.

Gmail sirf 7 din tak notify karne ka wada karta hai. Expiry khud mein problem nahi:

| | |
|---|---|
| Check | har ghante |
| Renew | jab 7 mein se 3 din se kam bache |
| Fail hone pe | agle ghante phir, agle din nahi |
| Mail rukne se pehle koshishein | lagbhag 70 |

Jaldi renew karne ka kharcha ek API call hai aur wo 7 din ka clock reset kar deta hai — toh ye margin muft hai.

**Expire ho jaye tab bhi mail khota nahi.** Renew hote hi `lastHistoryId` se catch-up hota hai. App itne din band raha ki Gmail ki history hi khatam ho gayi, toh fallback 500 recent mail padh leta hai. Ek mail do baar padhna muft hai — Gmail id unique hai.

**Asli khatra:** renewal baar-baar fail ho aur kisi ko pata na chale — token revoke, ya kisi ne topic se Gmail ka Publisher role hata diya.

> Jis mailbox ke baare mein koi notify hi nahi kar raha, wo bilkul waisa dikhta hai jaisa aisa mailbox jisme koi naya order nahi aaya.

Isliye wajah `gmail_watch_state.last_watch_error` pe **likhi** jati hai, sirf log mein nahi — log jo koi padhta hi nahi wo warning nahi hoti — aur `GET /api/v1/mail-orders/mailbox` use **Google ko call kiye bina** batata hai, kyunki ye sawaal poochha hi tab jata hai jab Google tak pahunch nahi ho rahi.

### 3.9 OCR kahin nahi

Scan wala PDF, jisme text layer hai hi nahi, `NEEDS_REVIEW` mein jata hai is sandesh ke saath: *"ye scan ya tasveer hai; ise haath se dalna padega."*

OCR lagate toh ek anishchitta do ban jati. Galat padha hua digit quantity mein bilkul sahi digit jaisa dikhta hai jab tak wo order tak pahunchta hai.

### 3.10 Approval gate, aur SR banane ka logic dobara nahi likha

`approve()` saadharan SR create payload banata hai aur [SROrderService](../src/main/java/D/A/P/ERP/service/SROrderService.java) ko de deta hai. Mail se bana order **wahi** validation, numbering aur audit se guzarta hai jo haath se bane order se.

SR bhi **unapproved** hi banta hai, bilkul haath se bane order ki tarah. Mail approve karna order **banata** hai, usse approve nahi karta.

Status (`READY` / `NEEDS_REVIEW`) sirf salah hai, gate nahi. Approve apni 4 shart khud us waqt check karta hai — kyunki status tab tay hua tha jab mail padhi gayi thi, aur uske baad admin usme badlav kar chuka hai.

### 3.11 SKU jo approve karte waqt banta hai

Line kisi SKU se match na ho toh approve par SKU ban jata hai.

| Mail ne kya diya | SKU ka `itemCode` |
|---|---|
| koi code, jo master mein nahi hai | **wahi code** — taaki agli baar wahi item match ho jaye |
| koi code hi nahi | `AUTO-000001`, `AUTO-000002`, ... |
| aisa code jo kisi aur SKU ka hai | `AUTO-` series, kyunki column unique hai |

AUTO wala number pehle se diye gaye codes se nikaal kar **aage badha kar free milne tak chalaya** jata hai — beech ka koi SKU delete ho jaye toh bhi naya code kisi chaalu code se nahi takrayega. (Yahi anushasan PO number mein bhi hai.)

Naya SKU sirf wahi rakhta hai jo mail ne kaha. Size, colour, unit, GSM, stages — sab khaali. `skuAutoCreated: true` line pe isi liye hai: ye SKU **banaya nahi ja sakta** jab tak koi ye sab na bhar de.

### 3.12 Ek thread, jaan-boojh kar

[MailOrderAsyncConfig](../src/main/java/D/A/P/ERP/config/MailOrderAsyncConfig.java) ek hi thread deta hai.

Mail ghante mein kuch hi aate hain, aur ek mail padhne ka matlab ek model call jo seconds leta hai. Ek-ek karke karne se wo arrival ke kram mein rehte hain, bill andaaze mein rehta hai, aur 20 mail ek saath aa jayein toh 20 model call ek saath nahi khulte.

Queue us bheed ko sokh leti hai. Queue bhar jaye toh task phenka nahi jata — caller khud chala leta hai. Dheema, par kuch khota nahi, jo orders ke liye sahi taraf hai.

### 3.13 Wahi bucket, naya prefix

Order documents SKU images ke **usi bucket** mein jate hain, prefix `Mail Order/`. Neeche ka store byte store hai, use kabhi parvah thi hi nahi ki wo kya rakh raha hai.

Ek bucket = ek credentials, ek backup, ek bill.

Mail ka body yahan nahi jata — wo DB mein jata hai, kyunki wo text hai jo hamare paas pehle se hai aur aisi file hai jise koi kabhi nahi kholega.

### 3.14 Poora module band ho sakta hai

`erp.mail-order.enabled=false` (default) pe: na Gmail bean, na OpenAI bean, na thread, na scheduled job. Baaki ERP ko pata bhi nahi chalta.

Aur `enabled=true` ke saath koi setting missing ho toh app **startup pe hi** mana kar deti hai, batate hue ki kaunsi setting chahiye — pehli mail aane pe fail nahi hoti.

---

## 4. Kaunsi file kya karti hai

### 4.1 Settings aur startup

| File | Kya karti hai |
|---|---|
| [config/MailOrderProperties.java](../src/main/java/D/A/P/ERP/config/MailOrderProperties.java) | `erp.mail-order.*` ki saari settings — Gmail ke 5 value, AI ka key/model/limits, bucket prefix, attachment size. Kisi secret ka default nahi |
| [config/GmailConfig.java](../src/main/java/D/A/P/ERP/config/GmailConfig.java) | Refresh token se Gmail client banata hai. `enabled=false` pe bean banta hi nahi |
| [config/OpenAiConfig.java](../src/main/java/D/A/P/ERP/config/OpenAiConfig.java) | OpenAI client — 5 min timeout (bada PDF dheere padha jata hai), 3 retry |
| [config/MailOrderAsyncConfig.java](../src/main/java/D/A/P/ERP/config/MailOrderAsyncConfig.java) | Wo ek thread + `@Scheduled`/`@Async` chaalu karna |

### 4.2 Mail aane pe

| File | Kya karti hai |
|---|---|
| [controller/GmailPushController.java](../src/main/java/D/A/P/ERP/controller/GmailPushController.java) | `POST /public/gmail/push`. Token constant-time compare se check, phir **turant 200**. Samajh na aane wali body pe bhi 200 — jise padh nahi sake wo chauthi koshish mein bhi nahi padhi jayegi |
| [service/mail/GmailNotificationService.java](../src/main/java/D/A/P/ERP/service/mail/GmailNotificationService.java) | Startup pe watch + catch-up, har ghante renewal, notification pe kaam, `sync()`, `mailboxStatus()` |
| [service/mail/GmailClient.java](../src/main/java/D/A/P/ERP/service/mail/GmailClient.java) | Gmail se har baat — `watch`, `history.list`, message fetch, attachment bytes, MIME tree walk. Attachment wo part hai jiska **file name** ho, type nahi dekha jata (bahut saare mail client PDF ko `application/octet-stream` bhejte hain) |
| [service/mail/GmailWatchStateService.java](../src/main/java/D/A/P/ERP/service/mail/GmailWatchStateService.java) | Wo ek row padhna/likhna. Pointer **sirf aage** badhta hai, kyunki Pub/Sub kram ka wada nahi karta |
| [entity/GmailWatchState.java](../src/main/java/D/A/P/ERP/entity/GmailWatchState.java) · [repo/GmailWatchStateRepository.java](../src/main/java/D/A/P/ERP/repo/GmailWatchStateRepository.java) | Wahi ek row: mailbox, `lastHistoryId`, expiry, aakhri error, aakhri notification |

### 4.3 Ek mail ka safar

| File | Kya karti hai |
|---|---|
| [service/mail/MailOrderIngestService.java](../src/main/java/D/A/P/ERP/service/mail/MailOrderIngestService.java) | **Module ka dil.** Dedupe → fetch → subject → attachments → source chuno → AI → match → check → row. Poora ek transaction |
| [service/mail/SubjectValidator.java](../src/main/java/D/A/P/ERP/service/mail/SubjectValidator.java) | Wo ek rule. Whitespace normalize, case-insensitive, `\b` se poora shabd |

Source chunne ka niyam: **attachment body se jeet jata hai** (buyer dono bheje toh mail covering note hai aur attachment order), aur ek se zyada padhne layak document hon toh pehla liya jata hai par mail flag ho jati hai — do order document ya toh ek order aur ek size chart hain, ya do order, aur ye sirf aadmi bata sakta hai.

### 4.4 File se text

| File | Kya karti hai |
|---|---|
| [service/mail/parse/DocumentParsers.java](../src/main/java/D/A/P/ERP/service/mail/parse/DocumentParsers.java) | Extension dekh kar parser chunna. Jo list mein nahi wo order hai hi nahi — logo, signature, calendar invite |
| [service/mail/parse/PdfDocumentParser.java](../src/main/java/D/A/P/ERP/service/mail/parse/PdfDocumentParser.java) | PDFBox, `setSortByPosition(true)` — page pe jahan cheez baithi hai us kram mein padho, file mein jis kram mein likhi hai us mein nahi |
| [service/mail/parse/ExcelDocumentParser.java](../src/main/java/D/A/P/ERP/service/mail/parse/ExcelDocumentParser.java) | POI. Sheet ka naam, row row, cell tab se alag. **Khaali cell bhi apni column ghere rehti hai** — warna uske baad sab khisak jata hai aur unit rate ban jata hai |
| [service/mail/parse/WordDocumentParser.java](../src/main/java/D/A/P/ERP/service/mail/parse/WordDocumentParser.java) | `.docx` body element-dar-element (table ko table rakhne ke liye) aur purana `.doc` HWPF se |
| [service/mail/parse/EmailBodyParser.java](../src/main/java/D/A/P/ERP/service/mail/parse/EmailBodyParser.java) | Plain text pehle. Sirf HTML ho toh Jsoup — par tag hatana kaafi nahi, `<tr>`/`<td>` ki layout bachani padti hai |
| [service/mail/parse/OrderTextNormalizer.java](../src/main/java/D/A/P/ERP/service/mail/parse/OrderTextNormalizer.java) | Sirf whitespace. **Line ke andar ke space chhuta nahi** — PDF se nikle text mein wahi column jode rakhte hain. Signature/quoted reply kaata nahi jata: ek line zyada kaatne se order ki line chupchaap chali jati hai |
| [service/mail/parse/DocumentText.java](../src/main/java/D/A/P/ERP/service/mail/parse/DocumentText.java) | Parser ka jawab: ya text, ya na padh paane ki wajah. Parser kabhi exception nahi pheknte |
| [service/mail/MailAttachmentStorageService.java](../src/main/java/D/A/P/ERP/service/mail/MailAttachmentStorageService.java) | Bucket. Path mein sequence number lagta hai — ek mail mein do `order.pdf` ho sakte hain |

### 4.5 AI

| File | Kya karti hai |
|---|---|
| [service/mail/ai/AiOrderExtractionService.java](../src/main/java/D/A/P/ERP/service/mail/ai/AiOrderExtractionService.java) | **Poore ERP mein ek hi jagah jo model se baat karti hai.** Sirf text → fixed shape. Na ye tay karti hai ki mail order thi, na master dekhti hai, na DB likhti hai |
| [service/mail/ai/OrderExtractionPrompt.java](../src/main/java/D/A/P/ERP/service/mail/ai/OrderExtractionPrompt.java) | Wo 9 rules, aur document ko marker ke beech data ki tarah dena |
| [service/mail/ai/OrderExtractionSchema.java](../src/main/java/D/A/P/ERP/service/mail/ai/OrderExtractionSchema.java) | `strict` JSON schema. Har field required, har field nullable |
| [payload/ai/ExtractedOrder.java](../src/main/java/D/A/P/ERP/payload/ai/ExtractedOrder.java) · [ExtractedOrderItem.java](../src/main/java/D/A/P/ERP/payload/ai/ExtractedOrderItem.java) | Jawab ka dhancha. Yahan koi uid nahi — sirf buyer ke shabd |

Document bahut lamba ho toh **aadha nahi padha jata** — bilkul nahi padha jata aur review mein chala jata hai. Aadha order poore vishwas se padha jana sabse bura natija hai: SR poora dikhta hai, bas page 6 wali line nahi hoti, aur aage kisi ko pata nahi chalta.

### 4.6 Master matching

| File | Kya karti hai |
|---|---|
| [service/mail/OrderMasterMatcher.java](../src/main/java/D/A/P/ERP/service/mail/OrderMasterMatcher.java) | Naam → Buyer, code → Currency, line → SKU (4 tarike), string → date |

Date sirf `yyyy-MM-dd` padhi jati hai. Doosra format yahan guess karte toh wahi ehtiyat khatam ho jati jiske liye prompt mein rule likha gaya hai.

Teen purani repository mein sirf lookup method jode gaye — `findByBuyerNameIgnoreCase`, `findByCurrencyCodeIgnoreCase`, `findByItemCodeIgnoreCase` waghairah. Koi purana behaviour nahi badla.

### 4.7 Database

| File | Kya karti hai |
|---|---|
| [entity/MailOrder.java](../src/main/java/D/A/P/ERP/entity/MailOrder.java) | Ek mail ki row — headers, order ke fields (dono roop mein), AI ka kharcha, SR ka link |
| [entity/MailOrderItem.java](../src/main/java/D/A/P/ERP/entity/MailOrderItem.java) | Ek line — buyer ke shabd + humara SKU + `evidence` |
| [entity/MailOrderAttachment.java](../src/main/java/D/A/P/ERP/entity/MailOrderAttachment.java) | Har file — **jo nahi kholi wo bhi**, wajah ke saath |
| [repo/MailOrderRepository.java](../src/main/java/D/A/P/ERP/repo/MailOrderRepository.java) | `findByGmailMessageId` — duplicate rokne ka pehla hissa. Doosra hissa column ka unique index hai |
| repo/MailOrderItemRepository · repo/MailOrderAttachmentRepository | Saadharan lookup |
| [enums/MailOrderStatus.java](../src/main/java/D/A/P/ERP/enums/MailOrderStatus.java) | RECEIVED · NOT_AN_ORDER · PROCESSING · NEEDS_REVIEW · READY · APPROVED · FAILED |
| [enums/OrderSourceType.java](../src/main/java/D/A/P/ERP/enums/OrderSourceType.java) | EMAIL_BODY · PDF · EXCEL · WORD |

`NOT_AN_ORDER` wali row rakhi jati hai, phenki nahi — *"mera order kahan gaya?"* ka jawab aksar wahin hota hai, aur `statusReason` wahi subject quote karta hai jo bheja gaya tha.

### 4.8 Admin ka API

| File | Kya karti hai |
|---|---|
| [controller/MailOrderController.java](../src/main/java/D/A/P/ERP/controller/MailOrderController.java) | `/api/v1/mail-orders` ke saare endpoint. ADMIN + SUPER_ADMIN only — wahi do role jo haath se SR bana sakte hain |
| [service/MailOrderService.java](../src/main/java/D/A/P/ERP/service/MailOrderService.java) | list, patch, line add/fix/delete, attachment download, **approve**, delete |
| [mapper/MailOrderMapper.java](../src/main/java/D/A/P/ERP/mapper/MailOrderMapper.java) | entity → response. List mein `bodyText`/`extractedJson` nahi jate — 50 mail ka matlab 50 poore PDF ka text hota |
| [payload/request/MailOrderUpdateRequest.java](../src/main/java/D/A/P/ERP/payload/request/MailOrderUpdateRequest.java) | Order ke apne field sudharna. Jo sent hai sirf wahi badalta hai |
| [payload/request/MailOrderItemRequest.java](../src/main/java/D/A/P/ERP/payload/request/MailOrderItemRequest.java) | Line jodna ya sudharna |
| [payload/response/MailOrderResponse.java](../src/main/java/D/A/P/ERP/payload/response/MailOrderResponse.java) | Approval screen jo dikhata hai |
| [payload/response/MailOrderItemResponse.java](../src/main/java/D/A/P/ERP/payload/response/MailOrderItemResponse.java) · [MailOrderAttachmentResponse.java](../src/main/java/D/A/P/ERP/payload/response/MailOrderAttachmentResponse.java) | Line aur file |
| [payload/response/MailboxStatusResponse.java](../src/main/java/D/A/P/ERP/payload/response/MailboxStatusResponse.java) | Mail aayega ya nahi — `healthy` aur ek `summary` jo jaisa hai waisa dikhane ke liye likha gaya hai |

### 4.9 Do chhoti utility

| File | Kya karti hai |
|---|---|
| [utils/MailAttachmentUrl.java](../src/main/java/D/A/P/ERP/utils/MailAttachmentUrl.java) | Download URL, taaki frontend ko bucket ke prefix ka pata na rakhna pade |
| [utils/MailOrderJson.java](../src/main/java/D/A/P/ERP/utils/MailOrderJson.java) | Apna Jackson. **Classpath pe do Jackson hain** — Spring Boot 4 ka Jackson 3 (`tools.jackson`), OpenAI SDK ka Jackson 2 (`com.fasterxml.jackson`). Spring se ObjectMapper mangte toh Jackson 3 wala milta, jo extraction records ke annotations nahi padh sakta |

---

## 5. Tests

Model ko test mein nahi bulaya jata — paisa lagta hai aur jawab har baar ek jaisa nahi hota. Toh **uske dono taraf ka sab kuch** test hota hai, aur wo kaafi hai.

| File | Kya jaanchta hai |
|---|---|
| [MailOrderReadingTest.java](../src/test/java/D/A/P/ERP/service/mail/MailOrderReadingTest.java) | Subject rule ke 15 case, aur teeno parser. **PDF/Excel/Word test ke andar hi banaye jate hain** — na network, na mailbox, na key |
| [MailOrderApprovalTest.java](../src/test/java/D/A/P/ERP/service/MailOrderApprovalTest.java) | approve → SR; SKU auto-create; AUTO- series; pehle se liya hua code; galat SKU sudharna; approve kya mana karta hai; approve dobara |
| [OrderExtractionSchemaTest.java](../src/test/java/D/A/P/ERP/service/mail/ai/OrderExtractionSchemaTest.java) | Schema aur record ke field naam milte hain |
| [GmailWatchRenewalTest.java](../src/test/java/D/A/P/ERP/service/mail/GmailWatchRenewalTest.java) | 3-din ka margin, fail pe dobara koshish, aur screen pe dikhne wale sentences |
| [GmailPushControllerTest.java](../src/test/java/D/A/P/ERP/controller/GmailPushControllerTest.java) | Bina token 403, galat token 403, bakwaas body pe bhi 200 |

`OrderExtractionSchemaTest` chhota lagta hai par zaroori hai. Schema aur record ko sirf milte hue naam jodte hain: record mein field jodo aur schema bhoolo toh wo hamesha ke liye `null`; schema mein jodo aur record bhoolo toh chupchaap phenk diya jata hai. **Dono mein na error aata hai na log** — bas orders mein kuch kam hota hai. Ye test unke beech khada akela pehredaar hai.

---

## 6. Jo jaan-boojh kar nahi kiya

| Nahi kiya | Kyun |
|---|---|
| OCR | Ek anishchitta do ban jati. Scan `NEEDS_REVIEW` mein |
| Fuzzy / similarity matching | Galat match chupchaap galat hota hai; match na hona shor machata hai |
| Buyer auto-create | Buyer legal entity hai. "ABC Textile" aur "ABC Textiles Pvt Ltd" do alag company hain |
| Duplicate PO number pe rok | Buyer sach mein usi number pe revision bhejta hai. Isliye bataya jata hai, roka nahi jata |
| Ek se zyada document se ek order jodna | Do document ka matlab ya ek order + ek chart, ya do order. Aadmi hi bata sakta hai |
| Lamba document kaat kar padhna | Aadha order poore vishwas se padha jana sabse bura natija hai |
| Signature/quoted reply kaatna | Ek line zyada kaatne se order ki line chali jati hai. Model ko kaha gaya hai, kaata nahi gaya |
| Mail ko label/delete karna | Scope `gmail.readonly`. Jo token ye nahi kar sakta, use koi bug bhi nahi karwa sakta |

---

## 7. Aage kya kiya ja sakta hai

Zaroori nahi, par socha gaya hai:

- **Re-extract button** — stored text pe dobara extraction chalana, bina mail dobara fetch kiye. Model badalne ke baad purani mail pe aazmane ke liye kaam aata
- **Buyer-wise seekhna** — jis buyer ki har mail mein admin wahi sudhaar karta hai, use yaad rakhna
- **Pub/Sub OIDC verification** — abhi query ka secret hai; Google ka signed token verify karna aur mazboot hai
- **`NEEDS_REVIEW` pe notification** — mail ya in-app, taaki queue dekhne ka intezaar na karna pade

---

## 8. Ek line mein

> Mail apne aap padh li jati hai, par SR order apne aap nahi banta. Model text se text nikalta hai; uid Java nikalta hai; faisla aadmi leta hai — aur jahan kuch pakka na ho, wahan `null` likha jata hai, anumaan nahi.
