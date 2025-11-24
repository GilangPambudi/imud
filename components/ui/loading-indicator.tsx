
import React from 'react';
import { Loader2 } from 'lucide-react';

interface LoadingIndicatorProps {
  message?: string;
}

const LoadingIndicator: React.FC<LoadingIndicatorProps> = ({
  message = 'Processing your Instagram files...'
}) => {
  return (
    <div className="flex flex-col items-center justify-center p-8">
      <Loader2 className="h-8 w-8 animate-spin text-primary mb-4" />
      <p className="text-lg font-medium">{message}</p>
      <p className="text-sm text-muted-foreground max-w-xs text-center">
        We&apos;re analyzing your files to identify accounts that don&apos;t follow you back. This may take a moment depending on the number of connections.
      </p>
    </div>
  );
};

export default LoadingIndicator;
