import {
  computed,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
  ViewChild,
  ChangeDetectionStrategy,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  FormGroup,
  FormGroupDirective,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { startWith } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DATE_LOCALE, MatOptionModule, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatRadioModule } from '@angular/material/radio';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../../../core/auth/auth.service';
import { TransactionService } from '../../../../core/services/transaction.service';
import { PaymentSourceService } from '../../../../core/services/payment-source.service';
import { CreditCard } from '../../../../shared/models/credit-card.model';
import {
  PaymentSourceType,
  Transaction,
  TransactionType,
} from '../../../../shared/models/transaction.model';
import { ExtractedReceiptData } from '../../../receipt-uploader/receipt-data.model';

@Component({
  selector: 'app-transaction-form',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatCardModule,
    MatDatepickerModule,
    MatRadioModule,
    MatSelectModule,
    MatOptionModule,
    MatCheckboxModule,
    MatProgressSpinnerModule,
    MatIconModule,
    MatTooltipModule,
    RouterLink,
  ],
  templateUrl: './transaction-form.component.html',
  styleUrls: ['./transaction-form.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager,
  providers: [provideNativeDateAdapter(), { provide: MAT_DATE_LOCALE, useValue: 'en-GB' }],
})
export class TransactionFormComponent {
  public TransactionType = TransactionType;
  public PaymentSourceType = PaymentSourceType;

  @ViewChild(FormGroupDirective) formDirective!: FormGroupDirective;

  transactionType = input<TransactionType>(TransactionType.Expense);
  isLoading = input(false);
  transaction = input<Transaction | null>(null);
  scannedData = input<ExtractedReceiptData | null>(null);
  activeReceiptData = signal<any>(null);

  submitted = output<Transaction>();
  openScanner = output<void>();

  isEditMode = signal(false);
  merchantConfidence = signal<number | null>(null);
  amountConfidence = signal<number | null>(null);
  dateConfidence = signal<number | null>(null);
  categoryConfidence = signal<number | null>(null);
  paymentMethodConfidence = signal<number | null>(null);

  suggestedCategoryText = signal<string | null>(null);
  suggestedPaymentText = signal<string | null>(null);

  needsReview = computed(() => {
    const dConf = this.dateConfidence();
    const aConf = this.amountConfidence();
    const mConf = this.merchantConfidence();

    return (
      (dConf !== null && dConf < 0.85) ||
      (aConf !== null && aConf < 0.85) ||
      (mConf !== null && mConf < 0.85)
    );
  });

  private fb = inject(FormBuilder);
  private authService = inject(AuthService);
  private transactionService = inject(TransactionService);
  private paymentSourceService = inject(PaymentSourceService);

  paymentMethods = toSignal(this.transactionService.getPaymentMethods(), { initialValue: [] });
  categories = toSignal(this.transactionService.getCategories(), { initialValue: [] });
  creditCards = signal<CreditCard[]>([]);
  debitCards = toSignal(this.paymentSourceService.getDebitCards(), { initialValue: [] });
  bankAccounts = toSignal(this.paymentSourceService.getBankAccounts(), { initialValue: [] });

  transactionForm: FormGroup = this.buildForm();

  constructor() {
    this.paymentSourceService
      .getCreditCards()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (cards) => this.creditCards.set(cards),
        error: (error) => console.error('Unable to load credit cards.', error),
      });

    const paymentSourceType = this.transactionForm.get('paymentSourceType');
    const paymentSourceTypeSignal = toSignal(
      paymentSourceType!.valueChanges.pipe(startWith(paymentSourceType!.value)),
      { initialValue: paymentSourceType!.value }
    );
    const paymentMethodId = this.transactionForm.get('paymentMethodId');
    const paymentMethodIdSignal = toSignal(
      paymentMethodId!.valueChanges.pipe(startWith(paymentMethodId!.value)),
      { initialValue: paymentMethodId!.value }
    );
    effect(() => {
      const type = paymentSourceTypeSignal() as PaymentSourceType | null;
      this.debitCards();
      this.bankAccounts();
      this.creditCards();
      this.paymentMethods();
      untracked(() => this.configurePaymentSource(type));
    });

    effect(() => {
      const type = paymentSourceTypeSignal() as PaymentSourceType | null;
      const methodId = paymentMethodIdSignal() as string | null;
      const methods = this.paymentMethods();

      if (type !== null || !methodId || methods.length === 0) return;

      const inferredType = this.inferLegacyPaymentSourceType(methodId);
      if (inferredType) {
        this.transactionForm.get('paymentSourceType')?.setValue(inferredType);
      }
    });

    effect(() => {
      const tx = this.transaction();
      untracked(() => {
        if (tx) {
          this.isEditMode.set(true);
          this.setFormValues(tx);
        } else {
          this.isEditMode.set(false);
          this.resetForm();
        }
      });
    });

    effect(() => {
      const data = this.scannedData();
      if (!data) return;

      untracked(() => {
        this.activeReceiptData.set(data);

        this.merchantConfidence.set(data?.merchantNameConfidence || null);
        this.amountConfidence.set(data?.totalAmountConfidence || null);
        this.dateConfidence.set(data?.transactionDateConfidence || null);

        this.categoryConfidence.set(data?.categoryConfidence || null);
        this.paymentMethodConfidence.set(data?.paymentMethodConfidence || null);

        this.suggestedCategoryText.set(data.rawCategoryText);
        this.suggestedPaymentText.set(data.rawPaymentMethodText);

        const itemsText = data?.lineItems?.length ? `Items: ${data.lineItems.join(', ')}` : '';
        const paymentSourceType = this.inferLegacyPaymentSourceType(data?.paymentMethodId);

        this.transactionForm.patchValue({
          name: data?.merchantName || '',
          amount: data?.amount || null,
          date: data?.transactionDate ? new Date(data.transactionDate + 'T00:00:00') : new Date(),
          description: itemsText,
          categoryId: data?.categoryId || null,
          paymentMethodId: data?.paymentMethodId || null,
          paymentSourceType,
          receiptUrl: data?.receiptId || '',
        });
      });
    });
  }

  private buildForm(): FormGroup {
    const form = this.fb.group({
      amount: [null, { validators: [Validators.required, Validators.min(0.01)] }],
      name: ['', { validators: [Validators.required, Validators.minLength(3)] }],
      type: [this.transactionType()],
      description: [''],
      date: [new Date(), { validators: [Validators.required] }],
      notes: [''],
      receiptUrl: [''],
      isCreditCardPurchase: [false],
      creditCardId: [{ value: null, disabled: true }],
      paymentSourceType: [null, Validators.required],
      paymentSourceId: [{ value: null, disabled: true }],
      isReimbursement: [false],
      categoryId: [null, { validators: [Validators.required] }],
      paymentMethodId: [null],
    });

    if (String(this.transactionType()).toLowerCase() === 'expense') {
      this.addExpenseControls(form);
    }

    return form;
  }

  private addExpenseControls(form: FormGroup) {
    form.addControl(
      'installment',
      this.fb.group({
        number: [
          { value: 1, disabled: true },
          [Validators.required, Validators.min(1), Validators.max(12)],
        ],
        interest: [{ value: 0, disabled: true }, [Validators.required, Validators.min(0)]],
      })
    );

    form.addControl(
      'reimbursement',
      this.fb.group({
        amount: [{ value: null, disabled: true }, [Validators.required, Validators.min(0.01)]],
        date: [{ value: new Date(), disabled: true }, Validators.required],
        reason: [{ value: '', disabled: true }, Validators.required],
      })
    );

    this.setupConditionalGroupToggle(form, 'isReimbursement', 'reimbursement');
  }

  private setupConditionalGroupToggle(form: FormGroup, checkboxName: string, groupName: string) {
    const checkbox = form.get(checkboxName);
    const group = form.get(groupName);

    if (checkbox && group) {
      const isEnabledSignal = toSignal(checkbox.valueChanges, { initialValue: checkbox.value });
      effect(() => {
        const isEnabled = isEnabledSignal();
        untracked(() => {
          this.toggleGroupState(group, isEnabled);
        });
      });
    }
  }

  private configurePaymentSource(type: PaymentSourceType | null): void {
    const creditCardControl = this.transactionForm.get('creditCardId');
    const sourceControl = this.transactionForm.get('paymentSourceId');
    const paymentMethodControl = this.transactionForm.get('paymentMethodId');
    const installmentControl = this.transactionForm.get('installment');

    this.toggleControl(creditCardControl, type === PaymentSourceType.CreditCard);
    this.toggleControl(installmentControl, type === PaymentSourceType.CreditCard);
    if (type === PaymentSourceType.CreditCard) {
      this.installmentGroup.patchValue(
        {
          number: this.installmentGroup.get('number')?.value ?? 1,
          interest: this.installmentGroup.get('interest')?.value ?? 0,
        },
        { emitEvent: false }
      );
      if (creditCardControl?.value == null) {
        const availableCard = this.creditCards().find(
          (card) => card.syncStatus === undefined || card.syncStatus === 'Synced'
        );
        if (availableCard) creditCardControl?.setValue(availableCard.id, { emitEvent: false });
      }
    }

    if (type === PaymentSourceType.Debit && sourceControl?.value == null) {
      const firstDebitCard = this.debitCards()[0];
      if (firstDebitCard) sourceControl?.setValue(firstDebitCard.id, { emitEvent: false });
    } else if (type === PaymentSourceType.Transfer && sourceControl?.value == null) {
      const firstBankAccount = this.bankAccounts()[0];
      if (firstBankAccount) sourceControl?.setValue(firstBankAccount.id, { emitEvent: false });
    }

    this.toggleControl(
      sourceControl,
      type === PaymentSourceType.Debit || type === PaymentSourceType.Transfer
    );

    const hasDedicatedSources =
      (type === PaymentSourceType.Debit && this.debitCards().length > 0) ||
      (type === PaymentSourceType.Transfer && this.bankAccounts().length > 0);
    const hasFallbackOptions = this.fallbackPaymentMethods().length > 0;
    const needsFallback = this.needsGenericPaymentMethodFallback(type);

    if (type === null) {
      paymentMethodControl?.disable({ emitEvent: false });
    } else if (needsFallback && hasFallbackOptions) {
      paymentMethodControl?.enable({ emitEvent: false });
      paymentMethodControl?.setValidators(Validators.required);
      if (paymentMethodControl?.value == null) {
        const firstFallbackMethod = this.fallbackPaymentMethods()[0];
        if (firstFallbackMethod) {
          paymentMethodControl?.setValue(firstFallbackMethod.id, { emitEvent: false });
        }
      }
    } else {
      paymentMethodControl?.reset(null, { emitEvent: false });
      paymentMethodControl?.clearValidators();
      paymentMethodControl?.disable({ emitEvent: false });
    }

    if (type === PaymentSourceType.CreditCard) {
      creditCardControl?.setValidators(Validators.required);
    } else {
      creditCardControl?.clearValidators();
    }

    if (type === PaymentSourceType.Debit || type === PaymentSourceType.Transfer) {
      sourceControl?.setValidators(hasDedicatedSources ? Validators.required : null);
    } else {
      sourceControl?.clearValidators();
    }

    creditCardControl?.updateValueAndValidity({ emitEvent: false });
    sourceControl?.updateValueAndValidity({ emitEvent: false });
    paymentMethodControl?.updateValueAndValidity({ emitEvent: false });
    this.transactionForm
      .get('isCreditCardPurchase')
      ?.setValue(type === PaymentSourceType.CreditCard, { emitEvent: false });
  }

  private toggleControl(control: AbstractControl | null, enabled: boolean): void {
    if (!control) return;
    if (enabled) {
      control.enable({ emitEvent: false });
    } else {
      control.reset(null, { emitEvent: false });
      control.disable({ emitEvent: false });
    }
  }

  private needsGenericPaymentMethodFallback(type: PaymentSourceType | null): boolean {
    return (
      type === PaymentSourceType.Cash ||
      (type === PaymentSourceType.Debit && this.debitCards().length === 0) ||
      (type === PaymentSourceType.Transfer && this.bankAccounts().length === 0)
    );
  }

  private fallbackPaymentMethods(): any[] {
    const type = this.paymentSourceType;
    if (!type) return [];

    const expectedType = type === PaymentSourceType.CreditCard ? 'credit' : type.toLowerCase();
    const matchingMethods = this.paymentMethods().filter(
      (method: { type?: string }) => method.type?.toLowerCase() === expectedType
    );
    return matchingMethods.length > 0 ? matchingMethods : this.paymentMethods();
  }

  private toggleGroupState(control: AbstractControl, isEnabled: boolean) {
    if (isEnabled) {
      control.enable();
    } else {
      control.disable();
      control.reset();
    }
  }

  setFormValues(transaction: Transaction): void {
    const paymentSourceType =
      transaction.paymentSourceType ??
      (transaction.isCreditCardPurchase
        ? PaymentSourceType.CreditCard
        : this.inferLegacyPaymentSourceType(transaction.paymentMethodId));
    const formValues = {
      ...transaction,
      date: transaction.date ? new Date(transaction.date) : new Date(),
      paymentSourceType:
        paymentSourceType ?? (transaction.paymentMethodId ? null : PaymentSourceType.Cash),
      paymentSourceId:
        transaction.paymentSourceId ??
        (paymentSourceType === PaymentSourceType.CreditCard ? transaction.creditCardId : null),
    };

    this.transactionForm.patchValue(formValues);

    if (transaction.isReimbursement) {
      this.toggleGroupState(this.reimbursementGroup, true);
    }
  }

  private inferLegacyPaymentSourceType(paymentMethodId?: string | null): PaymentSourceType | null {
    const method = this.paymentMethods().find(
      (candidate: { id: string }) => candidate.id === paymentMethodId
    );
    const methodType = method?.type?.toLowerCase();
    if (methodType === 'cash') return PaymentSourceType.Cash;
    if (methodType === 'debit') return PaymentSourceType.Debit;
    if (methodType === 'credit') return PaymentSourceType.CreditCard;
    if (methodType === 'transfer') return PaymentSourceType.Transfer;
    return null;
  }

  onSubmit() {
    if (this.transactionForm.invalid) {
      this.transactionForm.markAllAsTouched();
      return;
    }

    const formValue = this.transactionForm.getRawValue();
    const selectedType = formValue.paymentSourceType as PaymentSourceType;
    const sourceId =
      selectedType === PaymentSourceType.CreditCard
        ? formValue.creditCardId
        : formValue.paymentSourceId;
    const submittedTransaction = {
      ...formValue,
      isCreditCardPurchase: selectedType === PaymentSourceType.CreditCard,
      creditCardId: selectedType === PaymentSourceType.CreditCard ? formValue.creditCardId : null,
      paymentSourceId: sourceId || null,
    };

    if (selectedType !== PaymentSourceType.CreditCard) delete submittedTransaction.installment;
    if (!formValue.isReimbursement) delete submittedTransaction.reimbursement;

    this.submitted.emit(submittedTransaction as Transaction);
    this.resetForm();
    this.isEditMode.set(false);
  }

  isMobile() {
    return window.innerWidth < 600;
  }

  triggerSubmit(): void {
    this.onSubmit();
  }

  get isExpense(): boolean {
    return String(this.transactionType()).toLowerCase() === 'expense';
  }

  get installmentGroup(): FormGroup {
    return this.transactionForm.get('installment') as FormGroup;
  }

  get reimbursementGroup(): FormGroup {
    return this.transactionForm.get('reimbursement') as FormGroup;
  }

  get isFormValid(): boolean {
    return this.transactionForm.valid;
  }

  get paymentSourceType(): PaymentSourceType | null {
    return this.transactionForm.get('paymentSourceType')?.value ?? null;
  }

  get showGenericPaymentMethodFallback(): boolean {
    return this.needsGenericPaymentMethodFallback(this.paymentSourceType);
  }

  get fallbackPaymentMethodOptions(): any[] {
    return this.fallbackPaymentMethods();
  }

  get selectedDebitCard(): boolean {
    return this.paymentSourceType === PaymentSourceType.Debit;
  }

  get selectedBankTransfer(): boolean {
    return this.paymentSourceType === PaymentSourceType.Transfer;
  }

  get selectedCreditCard(): boolean {
    return this.paymentSourceType === PaymentSourceType.CreditCard;
  }

  get selectedCash(): boolean {
    return this.paymentSourceType === PaymentSourceType.Cash;
  }

  get hasSynchronizedCreditCards(): boolean {
    return this.creditCards().some((card) => card.syncStatus === 'Synced' || !card.syncStatus);
  }

  get paymentSourceEmpty(): boolean {
    return (
      (this.selectedDebitCard && this.debitCards().length === 0) ||
      (this.selectedBankTransfer && this.bankAccounts().length === 0)
    );
  }

  resetForm() {
    const defaultValues = {
      amount: '',
      name: '',
      description: '',
      date: new Date(),
      notes: '',
      receiptUrl: '',
      type: this.transactionType(),
      categoryId: null,
      paymentMethodId: null,
      isCreditCardPurchase: false,
      creditCardId: null,
      paymentSourceType: null,
      paymentSourceId: null,
      isReimbursement: false,
    };

    if (this.formDirective) {
      this.formDirective.resetForm(defaultValues);
    } else {
      this.transactionForm.reset(defaultValues, { emitEvent: false });
    }

    this.categoryConfidence.set(null);
    this.paymentMethodConfidence.set(null);
    this.suggestedCategoryText.set(null);
    this.suggestedPaymentText.set(null);
    this.merchantConfidence.set(null);
    this.amountConfidence.set(null);
    this.dateConfidence.set(null);
    this.activeReceiptData.set(null);

    if (this.isExpense) {
      this.installmentGroup?.reset({ number: 1, interest: 0 }, { emitEvent: false });
      this.installmentGroup?.disable({ emitEvent: false });

      this.reimbursementGroup?.reset(
        { amount: null, date: new Date(), reason: '' },
        { emitEvent: false }
      );
      this.reimbursementGroup?.disable({ emitEvent: false });
    }
  }
}
