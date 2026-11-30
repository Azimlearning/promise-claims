import { Pipe, PipeTransform } from '@angular/core';
import { Money } from './api-types';
import { formatDay, formatInstant } from './clock';
import { ACTION_LABELS, LINE_LABELS, OUTCOME_LABELS, PROMISE_LABELS, STATUS_LABELS, label } from './labels';
import { formatAmount, formatMoney } from './money';

@Pipe({ name: 'instant' })
export class InstantPipe implements PipeTransform {
  transform = formatInstant;
}

@Pipe({ name: 'day' })
export class DayPipe implements PipeTransform {
  transform = formatDay;
}

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(money: Money): string {
    return formatMoney(money);
  }
}

@Pipe({ name: 'amount' })
export class AmountPipe implements PipeTransform {
  transform = formatAmount;
}

@Pipe({ name: 'label' })
export class LabelPipe implements PipeTransform {
  transform(code: string, kind: 'status' | 'line' | 'promise' | 'outcome' | 'action'): string {
    switch (kind) {
      case 'status':
        return label(STATUS_LABELS, code);
      case 'line':
        return label(LINE_LABELS, code);
      case 'promise':
        return label(PROMISE_LABELS, code);
      case 'outcome':
        return label(OUTCOME_LABELS, code);
      case 'action':
        return label(ACTION_LABELS, code);
    }
  }
}
