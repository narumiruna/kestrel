import { redirect } from 'next/navigation';

export default function LibraryEntry() {
  redirect('/dashboard/map?library=places');
}
