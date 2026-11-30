import { UserSessionDto } from './user-session-dto.model';

export interface AuthResponse {
  token: string;
  user: UserSessionDto;
}
