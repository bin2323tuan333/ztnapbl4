import { useNavigate } from 'react-router-dom';
import { getCurrentUser } from '@/shared/utils/auth.ts';

export function useLoginNavigation() {
    const navigate = useNavigate();

    const handleLoginClick = () => {
        const me = getCurrentUser();

        if (me == null) {
            navigate("/login");
            return;
        }

        if (me?.role === 'ADMIN') {
            navigate("/dashboard");
        } else {
            navigate("/portal");
        }
    };

    return { handleLoginClick };
}
