import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  BankAccount,
  CreateBankAccountRequest,
  CreateDebitCardRequest,
  DebitCard,
} from '../../shared/models/payment-source.model';
import { CreateCreditCardRequest, CreditCard } from '../../shared/models/credit-card.model';

@Injectable({
  providedIn: 'root',
})
export class PaymentSourceService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/payment-sources`;

  getBankAccounts(): Observable<BankAccount[]> {
    return this.http.get<BankAccount[]>(`${this.apiUrl}/bank-accounts`);
  }

  createBankAccount(request: CreateBankAccountRequest): Observable<BankAccount> {
    return this.http.post<BankAccount>(`${this.apiUrl}/bank-accounts`, request);
  }

  getDebitCards(): Observable<DebitCard[]> {
    return this.http.get<DebitCard[]>(`${this.apiUrl}/debit-cards`);
  }

  createDebitCard(request: CreateDebitCardRequest): Observable<DebitCard> {
    return this.http.post<DebitCard>(`${this.apiUrl}/debit-cards`, request);
  }

  getCreditCards(): Observable<CreditCard[]> {
    return this.http.get<CreditCard[]>(`${this.apiUrl}/credit-cards`);
  }

  createCreditCard(request: CreateCreditCardRequest): Observable<CreditCard> {
    return this.http.post<CreditCard>(`${this.apiUrl}/credit-cards`, request);
  }
}
