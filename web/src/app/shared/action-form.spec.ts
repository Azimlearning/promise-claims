import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject, throwError } from 'rxjs';
import { Claim } from '../core/api-types';
import { button, claim, text, type } from '../testing';
import { ActionForm, ActionSpec } from './action-form';

describe('ActionForm', () => {
  let fixture: ComponentFixture<ActionForm>;
  let host: HTMLElement;
  let reply: Subject<Claim>;
  let send: ReturnType<typeof vi.fn>;

  const spec: ActionSpec = { title: 'Make an offer', hint: 'Cannot exceed the reserve.', fields: 'AMOUNT', button: 'Send offer', done: 'Offer sent.' };

  async function show(change: Partial<ActionSpec> = {}) {
    reply = new Subject();
    send = vi.fn(() => reply);
    fixture = TestBed.createComponent(ActionForm);
    fixture.componentRef.setInput('spec', { ...spec, ...change });
    fixture.componentRef.setInput('send', send);
    fixture.componentRef.setInput('currency', 'MYR');
    await fixture.whenStable();
    host = fixture.nativeElement;
  }

  async function submit() {
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  const conflict = () =>
    reply.error(new HttpErrorResponse({ status: 409, error: { title: 'Conflict', status: 409, detail: 'The claim changed', code: 'CLAIM_CHANGED' } }));

  it('sends the amount as a contract string, not a number', async () => {
    await show();
    type(host, 'input', '1,500.5');
    type(host, 'textarea', '  Repair quote  ');
    await submit();
    expect(send).toHaveBeenCalledWith({ amount: '1500.50', reason: 'Repair quote' });
  });

  it('does not send an invalid form, and says what is wrong next to the field', async () => {
    await show();
    type(host, 'input', '12.345');
    await submit();
    expect(send).not.toHaveBeenCalled();
    const input = host.querySelector('input')!;
    expect(input.getAttribute('aria-invalid')).toBe('true');
    const error = host.querySelector('#' + input.getAttribute('aria-describedby')!.split(' ').pop()!)!;
    expect(error.textContent).toContain('amount');
  });

  it('has a label for every field', async () => {
    await show();
    for (const field of host.querySelectorAll('input, textarea')) {
      expect(host.querySelector(`label[for="${field.id}"]`), field.id).not.toBeNull();
    }
  });

  it('cannot be sent twice while it is running', async () => {
    await show({ fields: 'NONE' });
    await submit();
    expect(button(host, 'Send').disabled).toBe(true);
    await submit();
    expect(send).toHaveBeenCalledTimes(1);
  });

  it('explains a 409, keeps what was typed, and offers a reload', async () => {
    await show();
    const reload = vi.fn();
    fixture.componentInstance.reload.subscribe(reload);
    type(host, 'input', '1500');
    type(host, 'textarea', 'Repair quote');
    await submit();
    conflict();
    await fixture.whenStable();

    expect(text(host.querySelector('[role=alert]'))).toContain('changed');
    expect(text(host.querySelector('[role=alert]'))).toContain('kept');
    button(host, 'Load the latest version').click();
    await fixture.whenStable();

    expect(reload).toHaveBeenCalledTimes(1);
    expect(host.querySelector('[role=alert]')).toBeNull();
    expect(host.querySelector('input')!.value).toBe('1500');
    expect(host.querySelector('textarea')!.value).toBe('Repair quote');
  });

  it('never sends again by itself after a 409', async () => {
    await show({ fields: 'NONE' });
    await submit();
    conflict();
    await fixture.whenStable();
    button(host, 'Load the latest version').click();
    await fixture.whenStable();
    expect(send).toHaveBeenCalledTimes(1);
  });

  it('keeps the text but cannot be sent when the action is no longer allowed', async () => {
    await show();
    type(host, 'textarea', 'Repair quote');
    fixture.componentRef.setInput('available', false);
    await fixture.whenStable();
    expect(host.querySelector('textarea')!.value).toBe('Repair quote');
    expect(button(host, 'Send').disabled).toBe(true);
    await submit();
    expect(send).not.toHaveBeenCalled();
    expect(text(host)).toContain('no longer available');
  });

  it('shows the problem detail the server sent', async () => {
    await show({ fields: 'NONE' });
    send.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 422, error: { title: 'Unprocessable', status: 422, detail: 'Above the reserve', code: 'OFFER_ABOVE_RESERVE', correlationId: 'ref-1' } })),
    );
    await submit();
    expect(text(host.querySelector('[role=alert]'))).toContain('Above the reserve');
    expect(text(host.querySelector('[role=alert]'))).toContain('ref-1');
    expect(host.textContent).not.toContain('Load the latest version');
  });

  it('asks before an action that cannot be undone', async () => {
    await show({ fields: 'REASON', confirm: 'You cannot undo this.', button: 'Withdraw' });
    type(host, 'textarea', 'Repaired it myself');
    await submit();
    expect(send).not.toHaveBeenCalled();
    expect(text(host)).toContain('You cannot undo this.');

    button(host, 'Go back').click();
    await fixture.whenStable();
    expect(text(host)).not.toContain('You cannot undo this.');
    expect(host.querySelector('textarea')!.value).toBe('Repaired it myself');

    await submit();
    await submit();
    expect(send).toHaveBeenCalledWith({ amount: '', reason: 'Repaired it myself' });
  });

  it('reports the new claim and empties the form when it worked', async () => {
    await show({ fields: 'REASON' });
    const done = vi.fn();
    fixture.componentInstance.done.subscribe(done);
    type(host, 'textarea', 'All fine');
    await submit();
    const after = claim({ version: 4 });
    reply.next(after);
    await fixture.whenStable();
    expect(done).toHaveBeenCalledWith(after);
    expect(host.querySelector('textarea')!.value).toBe('');
  });
});
