import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormControl, FormRecord, ReactiveFormsModule, Validators } from '@angular/forms';
import { Claim, InfoItem } from '../core/api-types';
import { Command } from '../core/command';
import { CoreApi } from '../core/core-api';
import { uniqueId } from '../core/forms';
import { ProblemBox } from '../shared/problem-box';

/** The checklist. Items can be answered one at a time; only what was typed is sent. */
@Component({
  selector: 'app-answer-form',
  imports: [ReactiveFormsModule, ProblemBox],
  template: `
    <section class="card">
      <h2>Information we asked for</h2>
      <ul class="plain">
        @for (item of answered(); track item.itemId) {
          <li>
            <h3>{{ item.label }} <span class="tag">Answered</span></h3>
            <p class="muted">Why we need it: {{ item.whyNeeded }}</p>
            <p>{{ item.answer }}</p>
          </li>
        }
        @if (!available()) {
          @for (item of unanswered(); track item.itemId) {
            <li>
              <h3>{{ item.label }} <span class="tag">Not answered</span></h3>
              <p class="muted">Why we need it: {{ item.whyNeeded }}</p>
            </li>
          }
        }
      </ul>
      @if ((available() && unanswered().length) || typed()) {
        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          @for (item of unanswered(); track item.itemId) {
            <div class="field">
              <label [for]="id + item.itemId">{{ item.label }}</label>
              <p class="hint" [id]="id + item.itemId + '-why'">Why we need it: {{ item.whyNeeded }}</p>
              <textarea [id]="id + item.itemId" [formControlName]="item.itemId" maxlength="2000" [attr.aria-describedby]="id + item.itemId + '-why'"></textarea>
            </div>
          }
          @if (nothingTyped()) {
            <p class="field-error" role="alert">Answer at least one item. You can send the rest later.</p>
          }
          <app-problem-box [problem]="command.problem()" (reload)="loadLatest()" />
          @if (!available()) {
            <p class="note" role="status">Answers can no longer be sent. Your text is kept here so that you can copy it.</p>
          }
          <button type="submit" [disabled]="command.running() || !available()">Send answers</button>
          @if (command.running()) {
            <span role="status">Sending…</span>
          }
        </form>
      }
    </section>
  `,
})
export class AnswerForm {
  readonly claim = input.required<Claim>();
  readonly available = input.required<boolean>();
  readonly done = output<Claim>();
  readonly reload = output<void>();

  protected readonly command = new Command();
  protected readonly nothingTyped = signal(false);
  protected readonly typed = signal(false);
  protected readonly id = uniqueId();
  protected readonly form = new FormRecord<FormControl<string>>({});
  protected readonly answered = computed(() => this.items().filter((i) => i.answer));
  protected readonly unanswered = computed(() => this.items().filter((i) => !i.answer));

  private readonly items = computed<InfoItem[]>(() => this.claim().infoItems ?? []);
  private readonly api = inject(CoreApi);

  constructor() {
    // Controls are only ever added, so a reload keeps the text of items that are still unanswered.
    effect(() => {
      for (const item of this.unanswered()) {
        if (!this.form.contains(item.itemId)) {
          this.form.addControl(item.itemId, new FormControl('', { nonNullable: true, validators: Validators.maxLength(2000) }));
        }
      }
    });
  }

  protected submit(): void {
    if (!this.available()) {
      return;
    }
    const answers = this.unanswered()
      .map((item) => ({ itemId: item.itemId, answer: this.form.controls[item.itemId].value.trim() }))
      .filter((a) => a.answer !== '');
    this.nothingTyped.set(answers.length === 0);
    this.typed.set(answers.length > 0);
    if (answers.length === 0) {
      return;
    }
    const body = { expectedVersion: this.claim().version, answers };
    this.command.run(this.api.answerInfoRequest(this.claim().claimId, body), (claim) => {
      this.form.reset();
      this.typed.set(false);
      this.done.emit(claim);
    });
  }

  protected loadLatest(): void {
    this.command.clear();
    this.reload.emit();
  }
}
