import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, switchMap, throwError } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AuthService } from '../auth/auth.service';
import { CreateCreditCardRequest, CreditCard } from '../../shared/models/credit-card.model';
import { PaymentSourceService } from './payment-source.service';

@Injectable({
  providedIn: 'root',
})
export class CreditCardService {
  private readonly http = inject(HttpClient);
  private readonly authService = inject(AuthService);
  private readonly paymentSourceService = inject(PaymentSourceService);
  private readonly apiUrl = `${environment.cardServiceUrl}/api/credit-cards`;

  getCards(): Observable<CreditCard[]> {
    return this.withUserId((headers) => this.http.get<CreditCard[]>(this.apiUrl, { headers }));
  }

  createCard(request: CreateCreditCardRequest): Observable<CreditCard> {
    return this.paymentSourceService.createCreditCard(request);
  }

  private withUserId<T>(request: (headers: HttpHeaders) => Observable<T>): Observable<T> {
    const userId = this.authService.currentUser()?.id;
    if (userId) {
      return request(new HttpHeaders({ 'X-User-Id': userId }));
    }

    return this.authService.checkSession().pipe(
      switchMap((user) => {
        if (!user?.id) {
          return throwError(
            () => new Error('Authenticated user is required to access credit cards.')
          );
        }

        return request(new HttpHeaders({ 'X-User-Id': user.id }));
      })
    );
  }
}
