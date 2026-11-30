import { provideHttpClient, withXhr } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Validators } from '@angular/forms';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of, Subject } from 'rxjs';

import { TransactionService } from '../../../../core/services/transaction.service';
import { PaymentSourceService } from '../../../../core/services/payment-source.service';
import { CreditCard } from '../../../../shared/models/credit-card.model';
import { DebitCard } from '../../../../shared/models/payment-source.model';
import {
  PaymentSourceType,
  Transaction,
  TransactionType,
} from '../../../../shared/models/transaction.model';
import { TransactionFormComponent } from './transaction-form.component';

describe('TransactionFormComponent', () => {
  let component: TransactionFormComponent;
  let fixture: ComponentFixture<TransactionFormComponent>;
  let mockTransactionService: jasmine.SpyObj<TransactionService>;
  let mockPaymentSourceService: jasmine.SpyObj<PaymentSourceService>;

  beforeEach(async () => {
    (window as any).google = {
      accounts: {
        id: {
          initialize: jasmine.createSpy('initialize'),
          renderButton: jasmine.createSpy('renderButton'),
          prompt: jasmine.createSpy('prompt'),
        },
      },
    };

    mockTransactionService = jasmine.createSpyObj('TransactionService', [
      'getPaymentMethods',
      'getCategories',
    ]);

    mockTransactionService.getPaymentMethods.and.returnValue(of([]));
    mockTransactionService.getCategories.and.returnValue(of([]));
    mockPaymentSourceService = jasmine.createSpyObj<PaymentSourceService>('PaymentSourceService', [
      'getBankAccounts',
      'getDebitCards',
      'getCreditCards',
    ]);
    mockPaymentSourceService.getBankAccounts.and.returnValue(of([]));
    mockPaymentSourceService.getCreditCards.and.returnValue(of([]));
    mockPaymentSourceService.getDebitCards.and.returnValue(
      of([
        {
          id: 'debit-card-id',
          bankName: 'Santander',
          network: 'Visa',
          lastFourDigits: '1234',
          active: true,
        } satisfies DebitCard,
      ])
    );

    await TestBed.configureTestingModule({
      imports: [TransactionFormComponent, NoopAnimationsModule],
      providers: [
        provideHttpClient(withXhr()),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: TransactionService, useValue: mockTransactionService },
        { provide: PaymentSourceService, useValue: mockPaymentSourceService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(TransactionFormComponent);
    component = fixture.componentInstance;

    fixture.componentRef.setInput('transactionType', 'expense');
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should load catalog and render form on init', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('mat-label')?.textContent).toContain('Choose a date');
  });

  it('should emit submitted event with valid expense transaction data', () => {
    const spy = spyOn(component.submitted, 'emit');

    component.transactionForm.patchValue({
      amount: 100,
      name: 'Compra',
      type: 'expense',
      description: 'Descripción',
      date: new Date(),
      notes: '',
      receiptUrl: '',
      categoryId: 'dbfcd470-c014-4d84-8ad1-87321feca829',
      paymentSourceType: PaymentSourceType.Cash,
      paymentMethodId: null,
      isCreditCardPurchase: false,
      isReimbursement: false,
    });

    component.onSubmit();

    expect(spy).toHaveBeenCalledWith(
      jasmine.objectContaining({
        amount: 100,
        name: 'Compra',
        type: 'expense',
      })
    );
  });

  it('should emit submitted event with valid income transaction data', () => {
    fixture.componentRef.setInput('transactionType', 'income');
    fixture.detectChanges();

    spyOn(component.submitted, 'emit');

    component.transactionForm.get('installment')?.disable();
    component.transactionForm.get('reimbursement')?.disable();

    component.transactionForm.patchValue({
      amount: 100,
      name: 'Test income',
      type: 'income',
      categoryId: 'dbfcd470-c014-4d84-8ad1-87321feca829',
      paymentSourceType: PaymentSourceType.Cash,
      paymentMethodId: null,
      isCreditCardPurchase: false,
      isReimbursement: false,
    });

    component.onSubmit();

    expect(component.submitted.emit).toHaveBeenCalledWith(
      jasmine.objectContaining({
        amount: 100,
        name: 'Test income',
        type: 'income',
      })
    );
  });

  it('should log a message if the form is invalid', () => {
    const emitSpy = spyOn(component.submitted, 'emit');
    const markAsTouchedSpy = spyOn(component.transactionForm, 'markAllAsTouched');

    component.transactionForm.get('amount')?.setValue(null);
    component.onSubmit();

    expect(markAsTouchedSpy).toHaveBeenCalled();
    expect(emitSpy).not.toHaveBeenCalled();
  });

  it('should enable installment fields when isCreditCardPurchase is true', () => {
    const form = component.transactionForm;
    component.creditCards.set([
      {
        id: 'credit-card-id',
        bankName: 'Santander',
        network: 'Visa',
        lastFourDigits: '5678',
        creditLimit: 10000,
        isActive: true,
      } satisfies CreditCard,
    ]);
    form.get('paymentSourceType')?.setValue(PaymentSourceType.CreditCard);

    fixture.detectChanges();

    expect(form.get('creditCardId')?.enabled).toBeTrue();
    const numberControl = form.get('installment.number');
    const interestControl = form.get('installment.interest');

    expect(numberControl?.enabled).toBeTrue();
    expect(interestControl?.enabled).toBeTrue();
    expect(numberControl?.hasValidator(Validators.required)).toBeTrue();
    expect(numberControl?.value).toBe(1);
    expect(interestControl?.value).toBe(0);

    form.get('paymentSourceType')?.setValue(PaymentSourceType.Cash);
    fixture.detectChanges();
    form.get('paymentSourceType')?.setValue(PaymentSourceType.CreditCard);
    fixture.detectChanges();

    expect(numberControl?.value).toBe(1);
    expect(interestControl?.value).toBe(0);
  });

  it('should submit credit-card type and selected source without a separate checkbox', () => {
    const emitSpy = spyOn(component.submitted, 'emit');
    component.creditCards.set([
      {
        id: 'credit-card-id',
        bankName: 'Santander',
        network: 'Visa',
        lastFourDigits: '5678',
        creditLimit: 10000,
        isActive: true,
      } satisfies CreditCard,
    ]);

    component.transactionForm.patchValue({
      amount: 125,
      name: 'Purchase',
      type: 'expense',
      categoryId: 'category-id',
      paymentSourceType: PaymentSourceType.CreditCard,
      creditCardId: 'credit-card-id',
    });

    component.onSubmit();

    expect(emitSpy).toHaveBeenCalledWith(
      jasmine.objectContaining({
        paymentSourceType: PaymentSourceType.CreditCard,
        paymentSourceId: 'credit-card-id',
        creditCardId: 'credit-card-id',
        isCreditCardPurchase: true,
      })
    );
    expect(
      (fixture.nativeElement as HTMLElement).querySelector(
        'mat-checkbox[formControlName="isCreditCardPurchase"]'
      )
    ).toBeNull();
  });

  it('should require a configured debit card when Debit is selected', () => {
    const sourceControl = component.transactionForm.get('paymentSourceId');
    component.transactionForm.get('paymentSourceType')?.setValue(PaymentSourceType.Debit);
    fixture.detectChanges();

    expect(sourceControl?.enabled).toBeTrue();
    expect(sourceControl?.hasValidator(Validators.required)).toBeTrue();
    expect(sourceControl?.value).toBe('debit-card-id');
  });

  it('should select the first synchronized credit card when available', () => {
    component.transactionForm.get('paymentSourceType')?.setValue(PaymentSourceType.CreditCard);
    fixture.detectChanges();
    component.creditCards.set([
      {
        id: 'pending-credit-card-id',
        bankName: 'Pending Bank',
        network: 'Visa',
        lastFourDigits: '1111',
        creditLimit: 10000,
        syncStatus: 'Pending',
      },
      {
        id: 'synced-credit-card-id',
        bankName: 'Synced Bank',
        network: 'Visa',
        lastFourDigits: '2222',
        creditLimit: 10000,
        syncStatus: 'Synced',
      },
    ]);
    fixture.detectChanges();

    expect(component.transactionForm.get('creditCardId')?.value).toBe('synced-credit-card-id');
  });

  it('should select the first bank account when Transfer is selected', () => {
    fixture.destroy();
    mockPaymentSourceService.getBankAccounts.and.returnValue(
      of([
        {
          id: 'bank-account-id',
          bankName: 'Santander',
          accountType: 'Checking',
          active: true,
        },
      ])
    );

    fixture = TestBed.createComponent(TransactionFormComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('transactionType', 'expense');
    fixture.detectChanges();

    component.transactionForm.get('paymentSourceType')?.setValue(PaymentSourceType.Transfer);
    fixture.detectChanges();

    expect(component.transactionForm.get('paymentSourceId')?.value).toBe('bank-account-id');
  });

  it('should select a fallback payment method for Debit when no debit cards are available', () => {
    fixture.destroy();
    mockPaymentSourceService.getDebitCards.and.returnValue(of([]));
    mockTransactionService.getPaymentMethods.and.returnValue(
      of([{ id: 'debit-method-id', name: 'Debit account', type: 'debit' }])
    );

    fixture = TestBed.createComponent(TransactionFormComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('transactionType', 'expense');
    fixture.detectChanges();

    component.transactionForm.get('paymentSourceType')?.setValue(PaymentSourceType.Debit);
    fixture.detectChanges();

    expect(component.transactionForm.get('paymentMethodId')?.value).toBe('debit-method-id');
  });

  it('should select a fallback payment method for Cash when available', () => {
    fixture.destroy();
    mockTransactionService.getPaymentMethods.and.returnValue(
      of([{ id: 'cash-method-id', name: 'Cash wallet', type: 'cash' }])
    );

    fixture = TestBed.createComponent(TransactionFormComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('transactionType', 'expense');
    fixture.detectChanges();

    component.transactionForm.get('paymentSourceType')?.setValue(PaymentSourceType.Cash);
    fixture.detectChanges();

    expect(component.transactionForm.get('paymentMethodId')?.value).toBe('cash-method-id');
  });

  it('should infer an existing payment type after payment methods load', () => {
    fixture.destroy();
    const paymentMethods$ = new Subject<{ id: string; name: string; type: string }[]>();
    mockTransactionService.getPaymentMethods.and.returnValue(paymentMethods$.asObservable());
    mockPaymentSourceService.getDebitCards.and.returnValue(of([]));

    fixture = TestBed.createComponent(TransactionFormComponent);
    component = fixture.componentInstance;
    const transaction: Transaction = {
      amount: 25,
      name: 'Existing transaction',
      date: new Date().toISOString(),
      notes: '',
      type: TransactionType.Expense,
      isCreditCardPurchase: false,
      categoryId: 'category-id',
      paymentMethodId: 'existing-debit-method',
      userId: 'user-id',
      isReimbursement: false,
    };
    fixture.componentRef.setInput('transaction', transaction);
    fixture.detectChanges();

    expect(component.transactionForm.get('paymentSourceType')?.value).toBeNull();
    expect(component.transactionForm.get('paymentMethodId')?.value).toBe('existing-debit-method');

    paymentMethods$.next([{ id: 'existing-debit-method', name: 'Debit card', type: 'debit' }]);
    fixture.detectChanges();

    expect(component.transactionForm.get('paymentSourceType')?.value).toBe(PaymentSourceType.Debit);
    expect(component.transactionForm.get('paymentMethodId')?.value).toBe('existing-debit-method');
    expect(component.transactionForm.get('paymentMethodId')?.enabled).toBeTrue();
  });

  it('should enable reimbursement fields when isReimbursement is true', () => {
    const form = component.transactionForm;
    form.get('isReimbursement')?.setValue(true);

    fixture.detectChanges();

    const amountControl = form.get('reimbursement.amount');
    const dateControl = form.get('reimbursement.date');
    const reasonControl = form.get('reimbursement.reason');

    expect(amountControl?.enabled).toBeTrue();
    expect(dateControl?.enabled).toBeTrue();
    expect(reasonControl?.enabled).toBeTrue();
  });
});
