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
import { finalize } from 'rxjs';

import { CreditCardService } from '../../core/services/credit-card.service';
import {
  CreateCreditCardRequest,
  CreditCard,
} from '../../shared/models/credit-card.model';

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
  private readonly snackBar = inject(MatSnackBar);

  readonly cards = signal<CreditCard[]>([]);
  readonly isLoading = signal(true);
  readonly isSaving = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly cardForm = new FormGroup({
    bankName: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    network: new FormControl('Visa', { nonNullable: true, validators: [Validators.required] }),
    alias: new FormControl('', { nonNullable: true }),
    lastFourDigits: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/^\d{4}$/)],
    }),
    creditLimit: new FormControl<number | null>(null, [
      Validators.required,
      Validators.min(0.01),
    ]),
    closingDay: new FormControl<number | null>(null, [Validators.min(1), Validators.max(31)]),
    dueDay: new FormControl<number | null>(null, [Validators.min(1), Validators.max(31)]),
  });

  ngOnInit(): void {
    this.loadCards();
  }

  loadCards(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);
    this.creditCardService
      .getCards()
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: (cards) => this.cards.set(cards),
        error: () => this.errorMessage.set('Unable to load your credit cards.'),
      });
  }

  onSubmit(): void {
       console.log('Submitting form:');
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
    this.creditCardService
      .createCard(request)
      .pipe(finalize(() => this.isSaving.set(false)))
      .subscribe({
        next: (response) => {
          console.log('Credit card created successfully:', response);
          this.loadCards();
          this.cardForm.reset({ network: 'Visa' });
          this.snackBar.open('Credit card added successfully.', 'Close', { duration: 3000 });
        },
        error: (error) => {
          console.error('Error creating credit card:', error);
          this.snackBar.open('Unable to add the credit card.', 'Close', { duration: 4000 })
        }
      });
  }
}
