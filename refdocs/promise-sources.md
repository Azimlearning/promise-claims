# Promise: Sources & References

> The PRD is the decided view; this is the considered view, including what was rejected.

Last updated: 2026-11-30

---

## Founding context documents

| Document | Where | Note |
|---|---|---|
| Take-home brief | Local only, git-ignored | Confidential. Never commit or quote |
| Design session 2026-11-30 | `AI_JOURNAL.md`, `changelog/DECISIONS.md` | Rulings quoted exactly |

---

## External code & libraries

Planned versions, checked on 2026-11-30. Licenses must be confirmed when each is added (checklist: New dependency).

| Name | What it does for us | Status |
|---|---|---|
| Temurin JDK 25.0.5.1 | Java runtime and compiler | Portable install |
| Maven 3.10.2 | Java build | Portable install |
| Apache Kafka 4.4.0 | Event log; matches the client version Spring Boot 4.2 manages | Portable install |
| PostgreSQL 17.12 | Databases | Portable install |
| Node 24.22.3 | Angular 22 CLI needs `^22.22.3`, `^24.15.0` or `>=26` | Portable install |
| Spring Boot 4.2.0 | Backend framework; supports Java 17 to 27 | Planned |
| Spring Modulith 2.2.0 | Possible outbox | Undecided (PRD section 8) |
| Angular CLI 22.3.0 | Frontend | Planned |

---

## APIs & services

None. The app calls no external service.

---

## Reference material

### Rules and industry codes
- [BNM Claims Settlement Practices policy document](https://www.bnm.gov.my/documents/20124/948107/pd_claims_settlement_practices.pdf), issued 1 July 2024: paragraphs 10.2 to 10.29. Read as search extracts, not the full file. Check for amendments.
- [BNM FAQ](https://www.bnm.gov.my/documents/20124/938039/faq-csp-jan2025.pdf): timelines are mandatory minimum standards; insurers may be faster.
- [Singapore General Insurance Code of Practice](https://gia.org.sg/images/resources/For-Members/code_of_practice.pdf): acknowledge 3, request documents 7, decide 7, pay 10 business days.
- [Hong Kong Insurance Authority](https://www.ia.org.hk/en/legislative_framework/Conduct_in_Focus_Issue_07_(Special_Supplement_01).html): the passage read states principles.
- [California 10 CCR 2695.7](https://www.law.cornell.edu/regulations/california/10-CCR-2695.7): 40 days to decide; written reasons every 30 days; no unnecessary information requests.
- [NAIC model regulation 902](https://content.naic.org/sites/default/files/model-law-902.pdf): notice when more time is needed.

### What insurers and vendors do
- [Allianz Malaysia charter](https://www.allianz.com.my/personal/help-and-services/how-to-and-faqs/how-to-make-a-claim/non-motor-claims.html): deadlines start at documents, notification or report depending on amount.
- [Zurich Malaysia charter](https://www.zurich.com.my/about-zurich/the-zurich-story/our-promise-to-you): missing documents flagged within 5 working days.
- [ServiceNow SLA conditions](https://www.servicenow.com/docs/r/it-service-management/service-level-management/c_SLAConditions.html): pause, resume, reset.
- [ServiceNow reserve and payment approval](https://www.servicenow.com/docs/r/financial-services-operations/insurance-claims/approve-reserve-or-payment-amount.html): amounts above authority go to a manager.
- [Guidewire activity data](https://docs.guidewire.com/cloud/explore/app/usingExplore/topics/c_claims_ops_content.html): activities measured against SLA thresholds. No public account found of how waiting on a customer affects its clocks.

### The customer problem
- [J.D. Power 2026 US property claims](https://jdpower.com/business/press-releases/2026-us-property-claims-satisfaction-study)
- [J.D. Power 2026 US auto claims, reported](https://www.insurancejournal.com/news/national/2026/10/28/890511.htm): 804 against 390 for seamless communication across channels.

### Engineering
- [Fowler, Monolith First](https://martinfowler.com/bliki/MonolithFirst.html): tentative advice; also describes starting with a couple of larger services.
- [Spring Modulith events](https://docs.spring.io/spring-modulith/reference/events.html)
- [Google Rules of ML](https://developers.google.com/machine-learning/guides/rules-of-ml): do not use ML until you have data.
- [Outbox lessons at scale](https://zapier.com/blog/lessons-from-using-outbox-pattern-at-scale/)
- [A public project advertising SLA breach monitoring](https://github.com/Praharshita1275/Claimguard_kafka_spark). About 40 public repos were compared by title and description only.

---

## Considered and rejected

| Option | Why it looked good | Why it lost | Recorded in |
|---|---|---|---|
| Monolith | Simplest to run | Harder to justify Kafka inside one app | D-02 |
| Four microservices | Most distributed | Setup and failure cases exceed the time | D-02 |
| ML assignment | Learns from outcomes | No outcome data | D-09 |
| Handled-event table | Common duplicate protection | A missed event could leave totals wrong | D-07 |
| H2 | No install | Different locking | D-12 |
| "14 to 5 days" claims figure | Appeared in a search summary | The article appears to be about complaints | AI_JOURNAL 9 |
