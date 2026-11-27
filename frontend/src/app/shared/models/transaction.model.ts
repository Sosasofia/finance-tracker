export interface Installment {
  id: string;
  installmentNumber: number;
  amount: number;
  dueDate: Date;
  paymentDate: Date;
  isPaid: boolean;
}

export enum TransactionType {
  Income = 'Income',
  Expense = 'Expense',
}

export enum PaymentSourceType {
  Cash = 'Cash',
  Debit = 'Debit',
  CreditCard = 'CreditCard',
  Transfer = 'Transfer',
}

export interface Transaction {
  id?: string;
  amount: number;
  name: string;
  description?: string;
  date: string;
  notes: string;
  receiptUrl?: string;
  type: TransactionType;
  isCreditCardPurchase: boolean;
  categoryId: string;
  paymentMethodId?: string | null;
  paymentSourceType?: PaymentSourceType | null;
  paymentSourceId?: string | null;
  creditCardId?: string | null;
  userId: string;
  isReimbursement: boolean;
  installments?: Installment[];
  installment?: {
    number: number;
    interest: number;
  };
  reimbursement?: {
    amount: number;
    date: string;
    reason: string;
  };
}
