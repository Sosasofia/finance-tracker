export interface BankAccount {
  id: string;
  bankName: string;
  accountType: string;
  alias?: string;
  lastFourDigits?: string;
  active: boolean;
}

export interface CreateBankAccountRequest {
  bankName: string;
  accountType: string;
  alias?: string;
  lastFourDigits?: string;
}

export interface DebitCard {
  id: string;
  bankName: string;
  network: string;
  alias?: string;
  lastFourDigits: string;
  active: boolean;
}

export interface CreateDebitCardRequest {
  bankName: string;
  network: string;
  alias?: string;
  lastFourDigits: string;
}
