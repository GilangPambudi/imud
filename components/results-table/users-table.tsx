
import React from 'react';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { ArrowDownAZ, ArrowUpAZ, ArrowDown01, ArrowUp01 } from 'lucide-react';
import { SortField, SortOrder, UserData } from '@/types/instagram';

interface UsersTableProps {
  users: UserData[];
  sortField: SortField;
  sortOrder: SortOrder;
  onSort: (field: SortField) => void;
}

const UsersTable: React.FC<UsersTableProps> = ({
  users,
  sortField,
  sortOrder,
  onSort,
}) => {
  const getSortIcon = (field: SortField) => {
    if (sortField !== field) return null;
    if (field === 'username') {
      return sortOrder === 'asc' ? <ArrowDownAZ size={16} /> : <ArrowUpAZ size={16} />;
    } else {
      return sortOrder === 'asc' ? <ArrowDown01 size={16} /> : <ArrowUp01 size={16} />;
    }
  };

  return (
    <div className="overflow-x-auto">
      <Table className="text-base">
        <TableHeader>
          <TableRow>
            <TableHead
              className="cursor-pointer"
              onClick={() => onSort('username')}
            >
              <div className="flex items-center">
                Username {getSortIcon('username')}
              </div>
            </TableHead>
            <TableHead
              className="cursor-pointer"
              onClick={() => onSort('timestamp')}
            >
              <div className="flex items-center">
                Following Since {getSortIcon('timestamp')}
              </div>
            </TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {users.length === 0 ? (
            <TableRow>
              <TableCell colSpan={2} className="text-center py-10 text-muted-foreground">
                No results found
              </TableCell>
            </TableRow>
          ) : (
            users.map((user) => (
              <TableRow key={user.username}>
                <TableCell className="font-medium">
                  <a
                    href={user.href}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="text-primary hover:underline decoration-primary/30 underline-offset-4"
                  >
                    @{user.username}
                  </a>
                </TableCell>
                <TableCell>{user.formattedDate}</TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
    </div>
  );
};

export default UsersTable;
