import { RouterLink } from '@angular/router';
import { AgoPipe, ClockPipe, DayPipe, FirstPipe, MomentPipe, NumPipe, PluralPipe, PricePipe, SizePipe } from '../core/format';
import { Card, Empty, FileRow, Head, LessonTags, State, Stats, Steps } from './blocks';
import { Field, FileField, Kind, Password, Pills, Select } from './forms';
import { Avatar, Bar, Chip, Cover, Icon, Logo, Stars } from './graphics';

export const UI = [
  RouterLink,
  AgoPipe,
  ClockPipe,
  DayPipe,
  FirstPipe,
  MomentPipe,
  NumPipe,
  PluralPipe,
  PricePipe,
  SizePipe,
  Card,
  Empty,
  FileRow,
  Head,
  LessonTags,
  State,
  Stats,
  Steps,
  Field,
  FileField,
  Kind,
  Password,
  Pills,
  Select,
  Avatar,
  Bar,
  Chip,
  Cover,
  Icon,
  Logo,
  Stars,
] as const;
