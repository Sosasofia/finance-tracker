import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { catchError, finalize, forkJoin, of } from 'rxjs';

import { CreditCardService } from '../../core/services/credit-card.service';
import { PaymentSourceService } from '../../core/services/payment-source.service';
import { CreateCreditCardRequest, CreditCard } from '../../shared/models/credit-card.model';
import {
  BankAccount,
  CreateBankAccountRequest,
  CreateDebitCardRequest,
  DebitCard,
} from '../../shared/models/payment-source.model';

type AddSourceStep = 'closed' | 'choose' | 'credit-card' | 'debit-card' | 'bank-account';

@Component({
  selector: 'app-credit-cards',
  standalone: true,
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatSnackBarModule,
    ReactiveFormsModule,
  ],
  templateUrl: './credit-cards.component.html',
  styleUrl: './credit-cards.component.css',
})
export class CreditCardsComponent implements OnInit {
  private readonly creditCardService = inject(CreditCardService);
  private readonly paymentSourceService = inject(PaymentSourceService);
  private readonly snackBar = inject(MatSnackBar);

  readonly cards = signal<CreditCard[]>([]);
  readonly debitCards = signal<DebitCard[]>([]);
  readonly bankAccounts = signal<BankAccount[]>([]);
  readonly isLoading = signal(true);
  readonly isSaving = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly addSourceStep = signal<AddSourceStep>('closed');

  readonly cardForm = new FormGroup({
    bankName: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    network: new FormControl('Visa', { nonNullable: true, validators: [Validators.required] }),
    alias: new FormControl('', { nonNullable: true }),
    lastFourDigits: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^\d{4}$/)],
    }),
    creditLimit: new FormControl<number | null>(null, [Validators.required, Validators.min(0.01)]),
    closingDay: new FormControl<number | null>(null, [Validators.min(1), Validators.max(31)]),
    dueDay: new FormControl<number | null>(null, [Validators.min(1), Validators.max(31)]),
  });

  readonly debitCardForm = new FormGroup({
    bankName: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    network: new FormControl('Visa', { nonNullable: true, validators: [Validators.required] }),
    alias: new FormControl('', { nonNullable: true }),
    lastFourDigits: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^\d{4}$/)],
    }),
  });

  readonly bankAccountForm = new FormGroup({
    bankName: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    accountType: new FormControl('CHECKING', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    alias: new FormControl('', { nonNullable: true }),
    lastFourDigits: new FormControl('', {
      nonNullable: true,
      validators: [Validators.pattern(/^\d{4}$/)],
    }),
  });

  ngOnInit(): void {
    this.loadCards();
  }

  toggleAddSource(): void {
    this.addSourceStep.update((step) => (step === 'closed' ? 'choose' : 'closed'));
  }

  showAddSourceTypes(): void {
    this.addSourceStep.set('choose');
  }

  selectAddSourceType(step: Exclude<AddSourceStep, 'closed' | 'choose'>): void {
    this.addSourceStep.set(step);
  }

  loadCards(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);
    forkJoin({
      creditCards: this.paymentSourceService.getCreditCards(),
      statementCards: this.creditCardService.getCards().pipe(
        catchError((error) => {
          console.warn('Unable to load card-service statement details.', error);
          return of([]);
        })
      ),
      debitCards: this.paymentSourceService.getDebitCards(),
      bankAccounts: this.paymentSourceService.getBankAccounts(),
    })
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: ({ creditCards, statementCards, debitCards, bankAccounts }) => {
          const statementsByCardId = new Map(
            statementCards.map((card) => [card.id, card.currentStatement])
          );
          this.cards.set(
            creditCards.map((card) => ({
              ...card,
              currentStatement: statementsByCardId.get(card.id),
            }))
          );
          this.debitCards.set(debitCards);
          this.bankAccounts.set(bankAccounts);
        },
        error: () => this.errorMessage.set('Unable to load your payment sources.'),
      });
  }

  onSubmit(): void {
    if (this.cardForm.invalid || this.isSaving()) {
      this.cardForm.markAllAsTouched();
      return;
    }

    const value = this.cardForm.getRawValue();
    const request: CreateCreditCardRequest = {
      bankName: value.bankName,
      network: value.network,
      alias: value.alias || undefined,
      lastFourDigits: value.lastFourDigits,
      creditLimit: value.creditLimit!,
      closingDay: value.closingDay ?? undefined,
      dueDay: value.dueDay ?? undefined,
    };

    this.isSaving.set(true);
    this.paymentSourceService
      .createCreditCard(request)
      .pipe(finalize(() => this.isSaving.set(false)))
      .subscribe({
        next: () => {
          this.loadCards();
          this.cardForm.reset({ network: 'Visa' });
          this.addSourceStep.set('closed');
          this.snackBar.open('Credit card added successfully.', 'Close', { duration: 3000 });
        },
        error: (error) => {
          console.error('Error creating credit card:', error);
          this.snackBar.open('Unable to add the credit card.', 'Close', { duration: 4000 });
        },
      });
  }

  onDebitCardSubmit(): void {
    if (this.debitCardForm.invalid || this.isSaving()) {
      this.debitCardForm.markAllAsTouched();
      return;
    }

    const value = this.debitCardForm.getRawValue();
    const request: CreateDebitCardRequest = {
      bankName: value.bankName,
      network: value.network,
      alias: value.alias || undefined,
      lastFourDigits: value.lastFourDigits,
    };

    this.isSaving.set(true);
    this.paymentSourceService
      .createDebitCard(request)
      .pipe(finalize(() => this.isSaving.set(false)))
      .subscribe({
        next: () => {
          this.loadCards();
          this.debitCardForm.reset({ network: 'Visa' });
          this.addSourceStep.set('closed');
          this.snackBar.open('Debit card added successfully.', 'Close', { duration: 3000 });
        },
        error: () =>
          this.snackBar.open('Unable to add the debit card.', 'Close', { duration: 4000 }),
      });
  }

  onBankAccountSubmit(): void {
    if (this.bankAccountForm.invalid || this.isSaving()) {
      this.bankAccountForm.markAllAsTouched();
      return;
    }

    const value = this.bankAccountForm.getRawValue();
    const request: CreateBankAccountRequest = {
      bankName: value.bankName,
      accountType: value.accountType,
      alias: value.alias || undefined,
      lastFourDigits: value.lastFourDigits || undefined,
    };

    this.isSaving.set(true);
    this.paymentSourceService
      .createBankAccount(request)
      .pipe(finalize(() => this.isSaving.set(false)))
      .subscribe({
        next: () => {
          this.loadCards();
          this.bankAccountForm.reset({ accountType: 'CHECKING' });
          this.addSourceStep.set('closed');
          this.snackBar.open('Bank account added successfully.', 'Close', { duration: 3000 });
        },
        error: () =>
          this.snackBar.open('Unable to add the bank account.', 'Close', { duration: 4000 }),
      });
  }
}
